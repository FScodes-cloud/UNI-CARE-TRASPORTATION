package com.example.ui.admin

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusStatus
import com.example.data.model.BusStop
import com.example.data.model.Helpline
import com.example.data.model.RoleGrant
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.TripStatus
import com.example.data.model.UiState
import com.example.data.model.UniUser
import com.example.data.model.UserRole
import com.example.data.model.WaitingListEntry
import com.example.ui.components.MapBusPin
import com.example.ui.components.OsmBusMapView
import com.example.ui.components.formatMillisAge
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.AdminViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPortalScreen(
    user: UniUser,
    viewModel: AdminViewModel,
    onSignOut: () -> Unit,
    onSwitchPortalRequest: (() -> Unit)? = null
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val grantsState by viewModel.roleGrantsState.collectAsStateWithLifecycle()
    val busesState by viewModel.busesState.collectAsStateWithLifecycle()
    val routesState by viewModel.routesState.collectAsStateWithLifecycle()
    val stopsState by viewModel.stopsState.collectAsStateWithLifecycle()
    val tripsState by viewModel.tripsState.collectAsStateWithLifecycle()
    val notifState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val waitlistState by viewModel.waitlistState.collectAsStateWithLifecycle()
    val helplinesState by viewModel.helplinesState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val users: List<UniUser> = (usersState as? UiState.Success)?.data.orEmpty()
    val grants: List<RoleGrant> = (grantsState as? UiState.Success)?.data.orEmpty()
    val buses: List<Bus> = (busesState as? UiState.Success)?.data.orEmpty()
    val routes: List<BusRoute> = (routesState as? UiState.Success)?.data.orEmpty()
    val stops: List<BusStop> = (stopsState as? UiState.Success)?.data.orEmpty()
    val trips: List<Trip> = (tripsState as? UiState.Success)?.data.orEmpty()
    val notifications: List<TransportNotification> = (notifState as? UiState.Success)?.data.orEmpty()
    val waitlist: List<WaitingListEntry> = (waitlistState as? UiState.Success)?.data.orEmpty()
    val helplines: List<Helpline> = (helplinesState as? UiState.Success)?.data.orEmpty()

    val navItems = listOf(
        Triple("Overview", Icons.Default.Dashboard, "tab_admin_overview"),
        Triple("Fleet Map", Icons.Default.Map, "tab_admin_map"),
        Triple("Fleet", Icons.Default.DirectionsBus, "tab_admin_fleet"),
        Triple("Schedules", Icons.Default.Schedule, "tab_admin_schedules"),
        Triple("Reports", Icons.Default.Assessment, "tab_admin_reports")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("UniRide Admin", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${user.fullName} • Transport Control",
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
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("admin_sign_out_button")) {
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
                        0 -> AdminOverviewTab(
                            users = users,
                            buses = buses,
                            routes = routes,
                            trips = trips,
                            notifications = notifications,
                            waitlist = waitlist,
                            isBusy = isBusy,
                            onSeedSampleData = viewModel::seedSampleData,
                            onOpenTab = { selectedTab = it }
                        )

                        1 -> AdminLiveFleetMapTab(
                            buses = buses,
                            stops = stops,
                            trips = trips
                        )

                        2 -> AdminFleetAndRoutesTab(
                            buses = buses,
                            routes = routes,
                            stops = stops,
                            trips = trips,
                            drivers = users.filter { it.role == UserRole.DRIVER.raw || it.role == UserRole.ADMIN.raw },
                            onSaveBus = viewModel::saveBus,
                            onDeactivateBus = viewModel::deactivateBus,
                            onCreateRoute = viewModel::createRoute,
                            onToggleRouteActive = viewModel::toggleRouteActive,
                            onAddStop = viewModel::addStop,
                            onReorderStop = viewModel::reorderStop
                        )

                        3 -> AdminSchedulesAndDriversTab(
                            users = users,
                            roleGrants = grants,
                            buses = buses,
                            routes = routes,
                            trips = trips,
                            onProvisionStaff = viewModel::provisionStaffEmail,
                            onUpdateUserAccount = viewModel::updateUserAccount,
                            onScheduleTrip = viewModel::scheduleTrip,
                            onCancelTrip = viewModel::cancelTrip
                        )

                        4 -> AdminAlertsWaitlistReportsTab(
                            buses = buses,
                            routes = routes,
                            stops = stops,
                            trips = trips,
                            notifications = notifications,
                            waitlistEntries = waitlist,
                            helplines = helplines,
                            onAcknowledgeAlert = viewModel::acknowledgeAlert,
                            onPublishNotice = viewModel::publishNotice,
                            onAddHelpline = viewModel::addHelpline
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    users: List<UniUser>,
    buses: List<Bus>,
    routes: List<BusRoute>,
    trips: List<Trip>,
    notifications: List<TransportNotification>,
    waitlist: List<WaitingListEntry>,
    isBusy: Boolean,
    onSeedSampleData: () -> Unit,
    onOpenTab: (Int) -> Unit
) {
    val totalStudents = users.count { it.role == UserRole.STUDENT.raw }
    val totalDrivers = users.count { it.role == UserRole.DRIVER.raw }
    val activeRoutes = routes.count { it.active }
    val runningBuses = trips.count { it.tripStatus == TripStatus.ACTIVE.raw }
    val delayedBuses = buses.count { it.status == BusStatus.DELAYED.raw }
    val unavailableBuses = buses.count { it.status == BusStatus.UNAVAILABLE.raw }
    val fullBuses = buses.count { it.availableSeats == 0L || it.status == BusStatus.FULL.raw }
    val activeWaiting = waitlist.count { it.active }
    val unackAlerts = notifications.count { !it.acknowledged }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("UAJK Transport Operations", style = MaterialTheme.typography.headlineMedium)

        if (routes.isEmpty() || buses.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Initialize Pilot Dataset (Synthetic Sample Data)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Load sample UAJK Muzaffarabad routes (Chehla, City, King Abdullah Campus), stops, buses, helplines, and daily trips into Firestore.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onSeedSampleData,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("seed_uajk_data_button")
                    ) {
                        Text(if (isBusy) "Seeding Firestore..." else "Load UAJK Sample Pilot Data")
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiCard("Students", "$totalStudents", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            AdminKpiCard("Drivers", "$totalDrivers", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            AdminKpiCard("Buses", "${buses.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiCard("Active Routes", "$activeRoutes", StatusSuccess, Modifier.weight(1f))
            AdminKpiCard("Running Now", "$runningBuses", StatusSuccess, Modifier.weight(1f))
            AdminKpiCard("Waiting", "$activeWaiting", StatusWarning, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiCard("Delayed", "$delayedBuses", StatusWarning, Modifier.weight(1f))
            AdminKpiCard("Full", "$fullBuses", StatusError, Modifier.weight(1f))
            AdminKpiCard("Unavailable", "$unavailableBuses", StatusError, Modifier.weight(1f))
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recent Alerts ($unackAlerts unacknowledged)", style = MaterialTheme.typography.titleMedium)
                if (notifications.isEmpty()) {
                    Text("No alerts recorded yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    notifications.take(3).forEach { n ->
                        Text("• ${n.title}: ${n.message}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onOpenTab(1) }, modifier = Modifier.weight(1f)) {
                        Text("Live Fleet Map")
                    }
                    Button(onClick = { onOpenTab(4) }, modifier = Modifier.weight(1f)) {
                        Text("Manage Alerts")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminLiveFleetMapTab(
    buses: List<Bus>,
    stops: List<BusStop>,
    trips: List<Trip>
) {
    var selectedBus by remember { mutableStateOf<Bus?>(null) }

    val pins = remember(buses) {
        buses.mapNotNull { bus ->
            val lat = bus.lastLat
            val lng = bus.lastLng
            if (lat != null && lng != null) {
                MapBusPin(
                    bus = bus,
                    lat = lat,
                    lng = lng,
                    isSimulated = false,
                    lastUpdatedMs = bus.lastLocationAt?.toDate()?.time ?: 0L
                )
            } else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Live University Fleet Map", style = MaterialTheme.typography.titleLarge)
        Text(
            "Showing ${pins.size} buses with live GPS coordinates and ${stops.size} campus stops.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OsmBusMapView(
            stops = stops,
            busPins = pins,
            onBusPinSelected = { selectedBus = it },
            modifier = Modifier.height(320.dp)
        )

        selectedBus?.let { bus ->
            val trip = trips.firstOrNull { it.busId == bus.id }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Selected Bus: ${bus.busCode} (${bus.registrationNumber})", style = MaterialTheme.typography.titleMedium)
                    Text("Section: ${bus.section} • Seats: ${bus.availableSeats}/${bus.capacity}", style = MaterialTheme.typography.bodySmall)
                    Text("Driver: ${bus.assignedDriverName ?: "Unassigned"} • Status: ${bus.status}", style = MaterialTheme.typography.bodySmall)
                    if (trip != null) {
                        Text("Trip: ${trip.routeName} • ${trip.scheduledDeparture} (${trip.tripStatus})", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "Last GPS: ${bus.lastLocationAt?.toDate()?.time?.let { formatMillisAge(it) } ?: "No GPS received yet"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
