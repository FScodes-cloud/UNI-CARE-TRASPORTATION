package com.example.ui.driver

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusStop
import com.example.data.model.ProblemCategory
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.TripStatus
import com.example.data.model.UiState
import com.example.data.model.UniUser
import com.example.ui.components.EmptyTransitCard
import com.example.ui.components.SeatAvailabilityBar
import com.example.ui.components.TripAndBusStatusBadge
import com.example.ui.components.formatMillisAge
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.DriverViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverPortalScreen(
    user: UniUser,
    viewModel: DriverViewModel,
    onSignOut: () -> Unit,
    onSwitchPortalRequest: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val tripsState by viewModel.driverTripsState.collectAsStateWithLifecycle()
    val busesState by viewModel.busesState.collectAsStateWithLifecycle()
    val routesState by viewModel.routesState.collectAsStateWithLifecycle()
    val stopsState by viewModel.stopsState.collectAsStateWithLifecycle()
    val notifState by viewModel.driverNotificationsState.collectAsStateWithLifecycle()
    val tracking by viewModel.trackingStatus.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var pendingTripToStart by remember { mutableStateOf<Trip?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val hasLoc = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        val trip = pendingTripToStart
        pendingTripToStart = null
        if (hasLoc && trip != null) {
            viewModel.startTrip(context, trip)
        }
    }

    fun requestPermissionsAndStartTrip(trip: Trip) {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED

        if ((hasFine || hasCoarse) && !needsNotif) {
            viewModel.startTrip(context, trip)
        } else {
            pendingTripToStart = trip
            val perms = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            permissionLauncher.launch(perms)
        }
    }

    val trips = (tripsState as? UiState.Success)?.data.orEmpty()
    val buses = (busesState as? UiState.Success)?.data.orEmpty()
    val routes = (routesState as? UiState.Success)?.data.orEmpty()
    val stops = (stopsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notifState as? UiState.Success)?.data.orEmpty()

    val activeOrNextTrip = remember(trips) {
        trips.firstOrNull { it.tripStatus == TripStatus.ACTIVE.raw }
            ?: trips.firstOrNull { it.tripStatus == TripStatus.SCHEDULED.raw }
            ?: trips.firstOrNull()
    }
    val assignedBus = remember(buses, activeOrNextTrip, user.assignedBusId) {
        buses.firstOrNull { it.id == activeOrNextTrip?.busId }
            ?: buses.firstOrNull { it.id == user.assignedBusId }
            ?: buses.firstOrNull { it.assignedDriverId == user.userId }
    }
    val assignedRoute = remember(routes, activeOrNextTrip, assignedBus) {
        routes.firstOrNull { it.id == activeOrNextTrip?.routeId }
            ?: routes.firstOrNull { it.id == assignedBus?.assignedRouteId }
    }
    val routeStops = remember(stops, assignedRoute) {
        stops.filter { it.routeId == assignedRoute?.id }.sortedBy { it.stopSequence }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("UniRide Driver", style = MaterialTheme.typography.titleLarge)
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
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("driver_sign_out_button")) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Persistent GPS Sharing Status Banner
                Surface(
                    color = if (tracking.isTracking) StatusSuccess else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (tracking.isTracking) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("driver_gps_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (tracking.isTracking) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                            contentDescription = "GPS status",
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (tracking.isTracking) "GPS TRACKING ACTIVE (${tracking.busCode})" else "GPS Sharing Standby",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (tracking.isTracking && tracking.lastLat != null && tracking.lastLng != null) {
                                    "Lat ${String.format("%.4f", tracking.lastLat)}, Lng ${String.format("%.4f", tracking.lastLng)} (±${tracking.lastAccuracyMeters?.toInt() ?: 0}m) • ${formatMillisAge(tracking.lastUpdatedMs)}"
                                } else {
                                    "Location is shared automatically only during an active trip."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // Current Trip & Large Start/End Controls
                if (activeOrNextTrip == null) {
                    EmptyTransitCard(
                        title = "No Trip Assigned Today",
                        subtitle = "No daily trip has been scheduled for your driver account yet. Contact Transport Admin."
                    )
                } else {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${activeOrNextTrip.busCode} • ${activeOrNextTrip.registrationNumber}",
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Text(
                                        "${activeOrNextTrip.routeName} (${activeOrNextTrip.section})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Departure: ${activeOrNextTrip.scheduledDeparture} (${activeOrNextTrip.tripDate})",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                TripAndBusStatusBadge(
                                    tripStatus = activeOrNextTrip.tripStatus,
                                    busStatus = assignedBus?.status ?: "on_time",
                                    availableSeats = assignedBus?.availableSeats ?: activeOrNextTrip.availableSeats,
                                    delayMinutes = activeOrNextTrip.delayMinutes
                                )
                            }

                            val isScheduled = activeOrNextTrip.tripStatus == TripStatus.SCHEDULED.raw ||
                                activeOrNextTrip.tripStatus == TripStatus.UNAVAILABLE.raw
                            val isActive = activeOrNextTrip.tripStatus == TripStatus.ACTIVE.raw

                            if (isScheduled) {
                                Button(
                                    onClick = { requestPermissionsAndStartTrip(activeOrNextTrip) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .testTag("driver_start_trip_button")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("START TRIP & SHARE GPS", style = MaterialTheme.typography.titleMedium)
                                }
                            } else if (isActive) {
                                Button(
                                    onClick = { viewModel.endTrip(context, activeOrNextTrip) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .testTag("driver_end_trip_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("END TRIP & STOP GPS", style = MaterialTheme.typography.titleMedium)
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Trip Status: ${TripStatus.fromRaw(activeOrNextTrip.tripStatus).label}",
                                        modifier = Modifier.padding(14.dp),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = { showReportDialog = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("driver_report_problem_button")
                            ) {
                                Icon(Icons.Default.ReportProblem, contentDescription = null, tint = StatusWarning)
                                Spacer(Modifier.width(8.dp))
                                Text("Report Delay or Breakdown")
                            }
                        }
                    }
                }

                // Large-Button Seat Management
                if (assignedBus != null) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Seat Availability Control", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Updated ${formatTimestampShort(assignedBus.updatedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SeatAvailabilityBar(
                                availableSeats = assignedBus.availableSeats,
                                capacity = assignedBus.capacity
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val next = (assignedBus.availableSeats - 5L).coerceAtLeast(0L)
                                        viewModel.updateSeats(assignedBus, activeOrNextTrip, next)
                                    },
                                    modifier = Modifier.weight(1f).height(52.dp).testTag("seats_minus_5")
                                ) { Text("-5") }
                                OutlinedButton(
                                    onClick = {
                                        val next = (assignedBus.availableSeats - 1L).coerceAtLeast(0L)
                                        viewModel.updateSeats(assignedBus, activeOrNextTrip, next)
                                    },
                                    modifier = Modifier.weight(1f).height(52.dp).testTag("seats_minus_1")
                                ) { Text("-1") }
                                Button(
                                    onClick = {
                                        val next = (assignedBus.availableSeats + 1L).coerceAtMost(assignedBus.capacity)
                                        viewModel.updateSeats(assignedBus, activeOrNextTrip, next)
                                    },
                                    modifier = Modifier.weight(1f).height(52.dp).testTag("seats_plus_1")
                                ) { Text("+1") }
                                Button(
                                    onClick = {
                                        val next = (assignedBus.availableSeats + 5L).coerceAtMost(assignedBus.capacity)
                                        viewModel.updateSeats(assignedBus, activeOrNextTrip, next)
                                    },
                                    modifier = Modifier.weight(1f).height(52.dp).testTag("seats_plus_5")
                                ) { Text("+5") }
                            }
                            OutlinedButton(
                                onClick = { viewModel.updateSeats(assignedBus, activeOrNextTrip, 0L) },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("seats_mark_full")
                            ) {
                                Text("Mark Bus Full (0 Available)")
                            }
                        }
                    }
                }

                // Scheduled Stops
                if (routeStops.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Scheduled Route Stops (${assignedRoute?.routeCode ?: ""})", style = MaterialTheme.typography.titleMedium)
                            routeStops.forEach { stop ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${stop.stopSequence}. ${stop.stopName}", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${stop.waitingCount} waiting",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Today's Schedule List
                if (trips.size > 1) {
                    Text("Today's Assigned Schedule", style = MaterialTheme.typography.titleMedium)
                    trips.forEach { trip ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${trip.scheduledDeparture} • ${trip.routeName}", style = MaterialTheme.typography.titleSmall)
                                    Text("${trip.busCode} • ${trip.tripDate}", style = MaterialTheme.typography.bodySmall)
                                }
                                TripAndBusStatusBadge(
                                    tripStatus = trip.tripStatus,
                                    busStatus = "on_time",
                                    availableSeats = trip.availableSeats,
                                    delayMinutes = trip.delayMinutes
                                )
                            }
                        }
                    }
                }

                // Admin Notices
                Text("Transport Office Notifications", style = MaterialTheme.typography.titleMedium)
                if (notifications.isEmpty()) {
                    Text(
                        "No notifications from Transport Administration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    notifications.take(5).forEach { n ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall)
                                    Text(n.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReportDialog && activeOrNextTrip != null) {
        var selectedCategory by remember { mutableStateOf(ProblemCategory.TRAFFIC_DELAY) }
        var delayMinsText by remember { mutableStateOf("15") }
        var description by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report Transport Issue") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Select Issue Category", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ProblemCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = delayMinsText,
                        onValueChange = { delayMinsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Estimated Delay (minutes)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Brief Details (e.g., Roadwork near Domel)") },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mins = delayMinsText.toLongOrNull() ?: 0L
                        viewModel.reportProblem(context, activeOrNextTrip, selectedCategory, description, mins)
                        showReportDialog = false
                    },
                    enabled = description.trim().length >= 3
                ) { Text("Submit Alert") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }
}
