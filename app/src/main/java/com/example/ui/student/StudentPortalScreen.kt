package com.example.ui.student

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusStop
import com.example.data.model.ChatLog
import com.example.data.model.Helpline
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.UiState
import com.example.data.model.UniUser
import com.example.data.model.WaitingListEntry
import com.example.ui.components.EmptyTransitCard
import com.example.ui.components.SeatAvailabilityBar
import com.example.ui.components.TripAndBusStatusBadge
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.StudentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentPortalScreen(
    user: UniUser,
    viewModel: StudentViewModel,
    onSignOut: () -> Unit,
    onSwitchPortalRequest: (() -> Unit)? = null
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showProfileDialog by remember { mutableStateOf(false) }

    val routesState by viewModel.routesState.collectAsStateWithLifecycle()
    val stopsState by viewModel.stopsState.collectAsStateWithLifecycle()
    val busesState by viewModel.busesState.collectAsStateWithLifecycle()
    val tripsState by viewModel.tripsState.collectAsStateWithLifecycle()
    val notifState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val waitlistState by viewModel.myWaitlistState.collectAsStateWithLifecycle()
    val helplinesState by viewModel.helplinesState.collectAsStateWithLifecycle()
    val chatLogsState by viewModel.chatLogsState.collectAsStateWithLifecycle()

    val cachedLocation by viewModel.cachedLocation.collectAsStateWithLifecycle()
    val selectedBusId by viewModel.selectedBusId.collectAsStateWithLifecycle()
    val etaToStop by viewModel.etaToStop.collectAsStateWithLifecycle()
    val etaToUni by viewModel.etaToUniversity.collectAsStateWithLifecycle()
    val demoMode by viewModel.demoModeEnabled.collectAsStateWithLifecycle()
    val demoStep by viewModel.demoStepIndex.collectAsStateWithLifecycle()
    val streamingAi by viewModel.streamingAiReply.collectAsStateWithLifecycle()
    val isAiLoading by viewModel.isAiLoading.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusBanner()
        }
    }

    val routes: List<BusRoute> = (routesState as? UiState.Success)?.data.orEmpty()
    val stops: List<BusStop> = (stopsState as? UiState.Success)?.data.orEmpty()
    val buses: List<Bus> = (busesState as? UiState.Success)?.data.orEmpty()
    val trips: List<Trip> = (tripsState as? UiState.Success)?.data.orEmpty()
    val notifications: List<TransportNotification> = (notifState as? UiState.Success)?.data.orEmpty()
    val myWaitlist: List<WaitingListEntry> = (waitlistState as? UiState.Success)?.data.orEmpty()
    val helplines: List<Helpline> = (helplinesState as? UiState.Success)?.data.orEmpty()
    val chatLogs: List<ChatLog> = (chatLogsState as? UiState.Success)?.data.orEmpty()

    val navItems = listOf(
        Triple("Home", Icons.Default.Dashboard, "tab_student_home"),
        Triple("Track", Icons.Default.Map, "tab_student_track"),
        Triple("Waitlist", Icons.Default.Group, "tab_student_waitlist"),
        Triple("AI Help", Icons.Default.AutoAwesome, "tab_student_ai"),
        Triple("Helpline", Icons.Default.Call, "tab_student_helpline")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("UniRide Student", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${user.fullName} • ${user.identifier}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        if (onSwitchPortalRequest != null) {
                            TextButton(onClick = onSwitchPortalRequest) {
                                Text("Portals")
                            }
                        }
                        IconButton(onClick = { showProfileDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit profile")
                        }
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("student_sign_out_button")) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> StudentDashboardTab(
                            user = user,
                            routes = routes,
                            stops = stops,
                            buses = buses,
                            trips = trips,
                            notifications = notifications,
                            etaToStop = etaToStop,
                            onNavigateTab = { selectedTab = it }
                        )

                        1 -> StudentBusesAndMapTab(
                            user = user,
                            routes = routes,
                            stops = stops,
                            buses = buses,
                            trips = trips,
                            selectedBusId = selectedBusId,
                            cachedLocation = cachedLocation,
                            etaToStop = etaToStop,
                            etaToUniversity = etaToUni,
                            demoModeEnabled = demoMode,
                            demoStepIndex = demoStep,
                            onSelectSectionAndRoute = viewModel::updateSectionAndRoute,
                            onSelectBus = viewModel::selectBusForTracking,
                            onToggleDemoMode = viewModel::setDemoMode,
                            onAdvanceDemoStep = viewModel::advanceDemoStep,
                            onRefreshEtas = viewModel::refreshEtas
                        )

                        2 -> StudentWaitlistTab(
                            user = user,
                            routes = routes,
                            stops = stops,
                            myEntries = myWaitlist,
                            onJoinWaitingList = { r, s -> viewModel.joinWaitingList(user, r, s) },
                            onLeaveWaitingList = viewModel::leaveWaitingList
                        )

                        3 -> {
                            val selectedRoute = routes.firstOrNull { it.id == user.selectedRouteId }
                                ?: routes.firstOrNull { it.section.equals(user.section, true) }
                                ?: routes.firstOrNull()
                            val selectedStop = stops.firstOrNull { it.id == user.selectedStopId }
                            StudentAiAssistantTab(
                                chatLogs = chatLogs,
                                streamingReply = streamingAi,
                                isAiLoading = isAiLoading,
                                onSendQuestion = { q ->
                                    viewModel.sendAiQuestion(
                                        question = q,
                                        section = user.section,
                                        selectedRoute = selectedRoute,
                                        selectedStop = selectedStop,
                                        routes = routes,
                                        stops = stops,
                                        buses = buses,
                                        trips = trips,
                                        notifications = notifications,
                                        helplines = helplines
                                    )
                                }
                            )
                        }

                        4 -> StudentHelplineAndNoticesTab(
                            helplines = helplines,
                            notifications = notifications
                        )
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        var nameInput by remember(user.fullName) { mutableStateOf(user.fullName) }
        var rollInput by remember(user.identifier) { mutableStateOf(user.identifier) }
        var phoneInput by remember(user.phone) { mutableStateOf(user.phone.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Edit Student Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Full Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = rollInput,
                        onValueChange = { rollInput = it },
                        label = { Text("Roll Number") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Phone (Optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateProfile(nameInput, rollInput, phoneInput)
                    showProfileDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StudentDashboardTab(
    user: UniUser,
    routes: List<BusRoute>,
    stops: List<BusStop>,
    buses: List<Bus>,
    trips: List<Trip>,
    notifications: List<TransportNotification>,
    etaToStop: com.example.data.remote.EtaEstimate?,
    onNavigateTab: (Int) -> Unit
) {
    val selectedRoute = routes.firstOrNull { it.id == user.selectedRouteId }
        ?: routes.firstOrNull { it.section.equals(user.section, true) }
        ?: routes.firstOrNull()
    val selectedStop = stops.firstOrNull { it.id == user.selectedStopId }
        ?: stops.filter { it.routeId == selectedRoute?.id }.minByOrNull { it.stopSequence }
    val nextTrip = trips.firstOrNull {
        (selectedRoute == null || it.routeId == selectedRoute.id) &&
            it.section.equals(user.section, true)
    } ?: trips.firstOrNull()
    val nextBus = buses.firstOrNull { it.id == nextTrip?.busId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Welcome Header Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "Assalam-o-Alaikum, ${user.fullName}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Roll No: ${user.identifier} • ${user.section} Section",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (selectedRoute != null) {
                            "Route: ${selectedRoute.routeCode} — ${selectedRoute.routeName}" +
                                (selectedStop?.let { "\nStop: ${it.stopName}" } ?: "")
                        } else {
                            "No route selected yet — tap Track to choose your route"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Next Available Bus Card
        Text("Today's Next Bus", style = MaterialTheme.typography.titleLarge)
        if (nextTrip == null) {
            EmptyTransitCard(
                title = "No Scheduled Bus Found",
                subtitle = "Routes or schedules have not been published yet for the ${user.section} section.",
                actionLabel = "Browse Routes & Map",
                onAction = { onNavigateTab(1) }
            )
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${nextTrip.busCode} (${nextTrip.registrationNumber})", style = MaterialTheme.typography.titleLarge)
                            Text("Driver: ${nextTrip.driverName} • Departs ${nextTrip.scheduledDeparture}", style = MaterialTheme.typography.bodySmall)
                        }
                        TripAndBusStatusBadge(
                            tripStatus = nextTrip.tripStatus,
                            busStatus = nextBus?.status ?: "on_time",
                            availableSeats = nextBus?.availableSeats ?: nextTrip.availableSeats,
                            delayMinutes = nextTrip.delayMinutes
                        )
                    }
                    if (etaToStop != null) {
                        Text(
                            "Estimated arrival at ${selectedStop?.stopName ?: "your stop"}: ~${etaToStop.estimatedMinutes} min",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (!nextTrip.predictedArrival.isNullOrBlank()) {
                        Text(
                            "Scheduled campus arrival: ${nextTrip.predictedArrival}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    SeatAvailabilityBar(
                        availableSeats = nextBus?.availableSeats ?: nextTrip.availableSeats,
                        capacity = nextBus?.capacity ?: nextTrip.totalSeats
                    )
                    Button(
                        onClick = { onNavigateTab(1) },
                        modifier = Modifier.fillMaxWidth().testTag("dashboard_track_bus_button")
                    ) {
                        Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Live Map & Seat Tracker")
                    }
                }
            }
        }

        // Quick Actions Row
        Text("Quick Access", style = MaterialTheme.typography.titleMedium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(
                onClick = { onNavigateTab(2) },
                modifier = Modifier.weight(1f).testTag("quick_waitlist_button")
            ) {
                Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Waitlist")
            }
            FilledTonalButton(
                onClick = { onNavigateTab(3) },
                modifier = Modifier.weight(1f).testTag("quick_ai_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ask AI")
            }
        }
        FilledTonalButton(
            onClick = { onNavigateTab(4) },
            modifier = Modifier.fillMaxWidth().testTag("quick_helpline_button")
        ) {
            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Transport Helpline & Notices")
        }

        // Active Transport Notifications
        Text("Active Transport Notices (${notifications.size})", style = MaterialTheme.typography.titleMedium)
        if (notifications.isEmpty()) {
            Text(
                "No active delay or cancellation notices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            notifications.take(3).forEach { notif ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(notif.title, style = MaterialTheme.typography.titleSmall)
                            Text(notif.message, style = MaterialTheme.typography.bodySmall)
                            Text(
                                formatTimestampShort(notif.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
