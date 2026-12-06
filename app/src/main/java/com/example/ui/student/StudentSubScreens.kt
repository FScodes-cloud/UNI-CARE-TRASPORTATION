package com.example.ui.student

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CachedBusLocation
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusSection
import com.example.data.model.BusStop
import com.example.data.model.ChatLog
import com.example.data.model.Helpline
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.UniUser
import com.example.data.model.WaitingListEntry
import com.example.data.remote.EtaEstimate
import com.example.ui.components.EmptyTransitCard
import com.example.ui.components.MapBusPin
import com.example.ui.components.OsmBusMapView
import com.example.ui.components.SeatAvailabilityBar
import com.example.ui.components.TripAndBusStatusBadge
import com.example.ui.components.formatMillisAge
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.delay

@Composable
fun StudentBusesAndMapTab(
    user: UniUser,
    routes: List<BusRoute>,
    stops: List<BusStop>,
    buses: List<Bus>,
    trips: List<Trip>,
    selectedBusId: String?,
    cachedLocation: CachedBusLocation?,
    etaToStop: EtaEstimate?,
    etaToUniversity: EtaEstimate?,
    demoModeEnabled: Boolean,
    demoStepIndex: Int,
    onSelectSectionAndRoute: (BusSection, String?, String?) -> Unit,
    onSelectBus: (String) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onAdvanceDemoStep: (Int) -> Unit,
    onRefreshEtas: (Double, Double, BusStop?, BusStop?, Int) -> Unit
) {
    val activeSection = BusSection.fromRaw(user.section)
    val sectionRoutes = remember(routes, activeSection) {
        routes.filter { it.section.equals(activeSection.raw, ignoreCase = true) }
    }
    val selectedRoute = remember(sectionRoutes, routes, user.selectedRouteId) {
        sectionRoutes.firstOrNull { it.id == user.selectedRouteId }
            ?: sectionRoutes.firstOrNull()
            ?: routes.firstOrNull()
    }
    val routeStops = remember(stops, selectedRoute) {
        stops.filter { it.routeId == selectedRoute?.id }.sortedBy { it.stopSequence }
    }
    val selectedStop = remember(routeStops, user.selectedStopId) {
        routeStops.firstOrNull { it.id == user.selectedStopId } ?: routeStops.firstOrNull()
    }
    val universityStop = remember(routeStops) { routeStops.lastOrNull() }

    val routeTrips = remember(trips, selectedRoute, activeSection) {
        trips.filter {
            (selectedRoute == null || it.routeId == selectedRoute.id) &&
                it.section.equals(activeSection.raw, ignoreCase = true)
        }
    }
    val routeBuses = remember(buses, selectedRoute, activeSection) {
        buses.filter {
            (selectedRoute == null || it.assignedRouteId == selectedRoute.id) &&
                it.section.equals(activeSection.raw, ignoreCase = true)
        }
    }
    val activeBus = remember(routeBuses, selectedBusId) {
        routeBuses.firstOrNull { it.id == selectedBusId } ?: routeBuses.firstOrNull()
    }
    val activeTrip = remember(routeTrips, activeBus) {
        routeTrips.firstOrNull { it.busId == activeBus?.id } ?: routeTrips.firstOrNull()
    }

    LaunchedEffect(demoModeEnabled, routeStops.size) {
        if (demoModeEnabled && routeStops.isNotEmpty()) {
            while (true) {
                delay(4000L)
                onAdvanceDemoStep(routeStops.size)
            }
        }
    }

    val realLat = activeBus?.lastLat
    val realLng = activeBus?.lastLng
    val realTsMs = activeBus?.lastLocationAt?.toDate()?.time ?: 0L
    val hasRealGps = realLat != null && realLng != null
    val isStale = hasRealGps && (System.currentTimeMillis() - realTsMs > 60_000L)

    val demoStop = if (demoModeEnabled && routeStops.isNotEmpty()) {
        routeStops[demoStepIndex % routeStops.size]
    } else null

    val pinLat = when {
        demoStop != null -> demoStop.latitude
        hasRealGps -> realLat!!
        cachedLocation != null && cachedLocation.busId == activeBus?.id -> cachedLocation.lat
        else -> null
    }
    val pinLng = when {
        demoStop != null -> demoStop.longitude
        hasRealGps -> realLng!!
        cachedLocation != null && cachedLocation.busId == activeBus?.id -> cachedLocation.lng
        else -> null
    }
    val pinTs = when {
        demoStop != null -> System.currentTimeMillis()
        hasRealGps -> realTsMs
        cachedLocation != null && cachedLocation.busId == activeBus?.id -> cachedLocation.timestampMillis
        else -> 0L
    }

    LaunchedEffect(pinLat, pinLng, selectedStop?.id, universityStop?.id, activeTrip?.delayMinutes) {
        if (pinLat != null && pinLng != null) {
            onRefreshEtas(
                pinLat,
                pinLng,
                selectedStop,
                universityStop,
                (activeTrip?.delayMinutes ?: 0L).toInt()
            )
        }
    }

    val mapPins = remember(activeBus, pinLat, pinLng, demoStop, pinTs) {
        if (activeBus != null && pinLat != null && pinLng != null) {
            listOf(
                MapBusPin(
                    bus = activeBus,
                    lat = pinLat,
                    lng = pinLng,
                    isSimulated = demoStop != null,
                    lastUpdatedMs = pinTs
                )
            )
        } else {
            emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section & Route Selector Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Section & Route Selection", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BusSection.entries.forEach { sec ->
                        FilterChip(
                            selected = activeSection == sec,
                            onClick = {
                                val nextRoute = routes.firstOrNull { it.section.equals(sec.raw, true) }
                                val nextStop = stops.filter { it.routeId == nextRoute?.id }.minByOrNull { it.stopSequence }
                                onSelectSectionAndRoute(sec, nextRoute?.id, nextStop?.id)
                            },
                            label = { Text("${sec.raw} Buses") },
                            modifier = Modifier.testTag("student_section_chip_${sec.raw.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (sectionRoutes.isNotEmpty()) {
                    Text("Available Routes", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sectionRoutes.forEach { route ->
                            FilterChip(
                                selected = route.id == selectedRoute?.id,
                                onClick = {
                                    val firstStop = stops.filter { it.routeId == route.id }.minByOrNull { it.stopSequence }
                                    onSelectSectionAndRoute(activeSection, route.id, firstStop?.id)
                                },
                                label = { Text("${route.routeCode}: ${route.routeName}") },
                                modifier = Modifier.testTag("route_chip_${route.routeCode}")
                            )
                        }
                    }
                }
                if (routeStops.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Your Pickup Stop", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        routeStops.forEach { stop ->
                            FilterChip(
                                selected = stop.id == selectedStop?.id,
                                onClick = {
                                    onSelectSectionAndRoute(activeSection, selectedRoute?.id, stop.id)
                                },
                                label = { Text("${stop.stopSequence}. ${stop.stopName}") },
                                modifier = Modifier.testTag("stop_chip_${stop.id}")
                            )
                        }
                    }
                }
            }
        }

        // Live OpenStreetMap Tracking Panel
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live Bus Tracking (OpenStreetMap)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (hasRealGps && !demoModeEnabled) {
                                "GPS: ${String.format("%.4f", realLat)}, ${String.format("%.4f", realLng)} • ${formatMillisAge(realTsMs)}"
                            } else if (demoModeEnabled) {
                                "Demonstration simulation along ${selectedRoute?.routeCode ?: "route"}"
                            } else {
                                "Waiting for driver's active trip GPS broadcast"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                OsmBusMapView(
                    stops = routeStops,
                    busPins = mapPins,
                    selectedPickupStopId = selectedStop?.id,
                    isDemoMode = demoModeEnabled,
                    isStaleWarning = isStale && !demoModeEnabled,
                    isOfflineCacheNotice = !hasRealGps && !demoModeEnabled && cachedLocation != null && cachedLocation.busId == activeBus?.id,
                    onBusPinSelected = { onSelectBus(it.id) },
                    modifier = Modifier.height(270.dp)
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Science, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Demo Mode (Simulated GPS)", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = demoModeEnabled,
                        onCheckedChange = onToggleDemoMode,
                        modifier = Modifier.testTag("demo_mode_switch")
                    )
                }

                if (etaToStop != null || etaToUniversity != null) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            etaToStop?.let {
                                Text(
                                    "ETA to ${selectedStop?.stopName ?: "your stop"}: ~${it.estimatedMinutes} min (${it.distanceKm} km)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            etaToUniversity?.let {
                                Text(
                                    "ETA to University (${universityStop?.stopName ?: "Campus"}): ~${it.estimatedMinutes} min (${it.distanceKm} km)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                text = "Method: ${(etaToStop ?: etaToUniversity)?.sourceLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Today's Buses on Route
        Text("Today's Buses (${routeTrips.size})", style = MaterialTheme.typography.titleLarge)
        if (routeTrips.isEmpty() && routeBuses.isEmpty()) {
            EmptyTransitCard(
                title = "No Active Buses on Selected Route",
                subtitle = "No trips are scheduled on this section/route yet. Ask Transport Admin to schedule trips or switch section."
            )
        } else {
            routeTrips.forEach { trip ->
                val bus = buses.firstOrNull { it.id == trip.busId }
                val isSelected = bus?.id == activeBus?.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { bus?.let { onSelectBus(it.id) } }
                        .testTag("student_trip_card_${trip.busCode}"),
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${trip.busCode} • ${trip.registrationNumber}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${trip.section} Section • Driver: ${trip.driverName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TripAndBusStatusBadge(
                                tripStatus = trip.tripStatus,
                                busStatus = bus?.status ?: "on_time",
                                availableSeats = trip.availableSeats,
                                delayMinutes = trip.delayMinutes
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Departs: ${trip.scheduledDeparture}", style = MaterialTheme.typography.labelMedium)
                            if (!trip.predictedArrival.isNullOrBlank()) {
                                Text("Est. Arrival: ${trip.predictedArrival}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (!trip.delayReason.isNullOrBlank()) {
                            Text(
                                "Delay Note: ${trip.delayReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusWarning
                            )
                        }
                        SeatAvailabilityBar(
                            availableSeats = bus?.availableSeats ?: trip.availableSeats,
                            capacity = bus?.capacity ?: trip.totalSeats
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StudentWaitlistTab(
    user: UniUser,
    routes: List<BusRoute>,
    stops: List<BusStop>,
    myEntries: List<WaitingListEntry>,
    onJoinWaitingList: (BusRoute, BusStop) -> Unit,
    onLeaveWaitingList: (WaitingListEntry) -> Unit
) {
    val activeSection = BusSection.fromRaw(user.section)
    val selectedRoute = remember(routes, user.selectedRouteId, activeSection) {
        routes.firstOrNull { it.id == user.selectedRouteId }
            ?: routes.firstOrNull { it.section.equals(activeSection.raw, true) }
            ?: routes.firstOrNull()
    }
    val routeStops = remember(stops, selectedRoute) {
        stops.filter { it.routeId == selectedRoute?.id }.sortedBy { it.stopSequence }
    }
    val activeMyEntries = remember(myEntries) { myEntries.filter { it.active } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Your Waiting List Status", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    if (activeMyEntries.isEmpty()) {
                        Text(
                            "You are not currently in any stop waiting list.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        activeMyEntries.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.stopName, style = MaterialTheme.typography.titleSmall)
                                    Text("${entry.routeName} • Active since ${formatTimestampShort(entry.createdAt)}", style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedButton(
                                    onClick = { onLeaveWaitingList(entry) },
                                    modifier = Modifier.testTag("leave_waitlist_${entry.stopId}")
                                ) {
                                    Text("Leave")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Stops on ${selectedRoute?.routeName ?: "Selected Route"}",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Join the waiting list if your bus is full so drivers & transport admin see stop demand.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (selectedRoute == null || routeStops.isEmpty()) {
            item {
                EmptyTransitCard(
                    title = "No Stops Loaded",
                    subtitle = "Select an active route in Buses & Map or wait for Transport Admin to publish route stops."
                )
            }
        } else {
            items(routeStops, key = { it.id }) { stop ->
                val existingActive = activeMyEntries.firstOrNull { it.routeId == selectedRoute.id && it.stopId == stop.id }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${stop.stopSequence}. ${stop.stopName}", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Text("${stop.waitingCount} students waiting", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (existingActive != null) {
                            OutlinedButton(
                                onClick = { onLeaveWaitingList(existingActive) },
                                modifier = Modifier.testTag("leave_stop_btn_${stop.id}")
                            ) {
                                Text("Joined • Leave")
                            }
                        } else {
                            Button(
                                onClick = { onJoinWaitingList(selectedRoute, stop) },
                                modifier = Modifier.testTag("join_stop_btn_${stop.id}")
                            ) {
                                Text("Join Waitlist")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentAiAssistantTab(
    chatLogs: List<ChatLog>,
    streamingReply: String?,
    isAiLoading: Boolean,
    onSendQuestion: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val quickPrompts = listOf(
        "Which bus is running on my route today?",
        "Where is my bus currently?",
        "How many seats are available?",
        "Is my bus delayed and why?",
        "How can I contact the transport office?"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("UniRide AI Transport Assistant", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Grounded in live Firestore bus, route, seat & delay records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { q ->
                AssistChip(
                    onClick = { if (!isAiLoading) onSendQuestion(q) },
                    label = { Text(q, maxLines = 1) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (chatLogs.isEmpty() && streamingReply == null) {
                item {
                    EmptyTransitCard(
                        title = "Ask UniRide AI",
                        subtitle = "Tap a quick question above or ask about live buses, seats, pickup stop ETAs, delays, or helplines."
                    )
                }
            }
            items(chatLogs, key = { it.id }) { log ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
                        ) {
                            Text(log.question, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                            tonalElevation = 1.dp
                        ) {
                            Text(log.answer, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (streamingReply != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (streamingReply.isBlank()) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Checking live transport records...", style = MaterialTheme.typography.bodySmall)
                            } else {
                                Text(streamingReply, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask about your bus, route, or seats...") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input")
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    val q = inputText
                    inputText = ""
                    onSendQuestion(q)
                },
                enabled = !isAiLoading && inputText.isNotBlank(),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ai_chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send question")
            }
        }
    }
}

@Composable
fun StudentHelplineAndNoticesTab(
    helplines: List<Helpline>,
    notifications: List<TransportNotification>
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Transport Office Helplines", style = MaterialTheme.typography.titleLarge)
        }
        if (helplines.isEmpty()) {
            item {
                Text(
                    "No helplines published yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(helplines, key = { it.id }) { helpline ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(helpline.department, style = MaterialTheme.typography.titleMedium)
                            Text("${helpline.contactName} • ${helpline.contactNumber}", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${helpline.contactNumber}"))
                                context.startActivity(intent)
                            },
                            modifier = Modifier.testTag("call_helpline_${helpline.id}")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Call helpline", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Call")
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Delay Alerts & Transport Notices", style = MaterialTheme.typography.titleLarge)
        }
        if (notifications.isEmpty()) {
            item {
                EmptyTransitCard(
                    title = "No Active Alerts",
                    subtitle = "All scheduled campus shuttles are operating normally."
                )
            }
        } else {
            items(notifications, key = { it.id }) { notif ->
                val badgeColor = when (notif.notificationType) {
                    "breakdown", "cancellation" -> StatusError
                    "delay", "road_blockage", "route_problem" -> StatusWarning
                    else -> StatusSuccess
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = badgeColor.copy(alpha = 0.14f),
                                contentColor = badgeColor,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = notif.notificationType.replace("_", " ").uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                formatTimestampShort(notif.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(notif.title, style = MaterialTheme.typography.titleMedium)
                        Text(notif.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
