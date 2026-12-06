package com.example.ui.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusSection
import com.example.data.model.BusStatus
import com.example.data.model.BusStop
import com.example.data.model.Helpline
import com.example.data.model.RoleGrant
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.TripStatus
import com.example.data.model.UniUser
import com.example.data.model.UserRole
import com.example.data.model.WaitingListEntry
import com.example.ui.components.EmptyTransitCard
import com.example.ui.components.TripAndBusStatusBadge
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminFleetAndRoutesTab(
    buses: List<Bus>,
    routes: List<BusRoute>,
    stops: List<BusStop>,
    trips: List<Trip>,
    drivers: List<UniUser>,
    onSaveBus: (String?, String, String, Long, BusSection, String?, UniUser?, BusStatus) -> Unit,
    onDeactivateBus: (Bus, List<Trip>) -> Unit,
    onCreateRoute: (String, String, BusSection, Long, Double) -> Unit,
    onToggleRouteActive: (BusRoute) -> Unit,
    onAddStop: (BusRoute, String, Double, Double, String?) -> Unit,
    onReorderStop: (BusRoute, List<BusStop>, Int, Boolean) -> Unit
) {
    var showAddBus by remember { mutableStateOf(false) }
    var showAddRoute by remember { mutableStateOf(false) }
    var stopTargetRoute by remember { mutableStateOf<BusRoute?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Fleet Buses (${buses.size})", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { showAddBus = true }, modifier = Modifier.testTag("admin_add_bus_button")) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Add Bus")
            }
        }

        if (buses.isEmpty()) {
            EmptyTransitCard(
                title = "No Buses Configured",
                subtitle = "Add a bus or load UAJK sample pilot data from Overview."
            )
        } else {
            buses.forEach { bus ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${bus.busCode} • ${bus.registrationNumber}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${bus.section} • ${bus.availableSeats}/${bus.capacity} seats • Status: ${bus.status}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Driver: ${bus.assignedDriverName ?: "Unassigned"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (bus.status != BusStatus.INACTIVE.raw) {
                            IconButton(onClick = { onDeactivateBus(bus, trips) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Deactivate bus", tint = StatusError)
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Routes & Stops (${routes.size})", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { showAddRoute = true }, modifier = Modifier.testTag("admin_add_route_button")) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Add Route")
            }
        }

        routes.forEach { route ->
            val routeStops = stops.filter { it.routeId == route.id }.sortedBy { it.stopSequence }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${route.routeCode}: ${route.routeName}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${route.section} • ${route.distanceKm} km • ${route.estimatedDurationMinutes} min • ${if (route.active) "Active" else "Inactive"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = { onToggleRouteActive(route) }) {
                            Text(if (route.active) "Deactivate" else "Activate")
                        }
                    }
                    routeStops.forEachIndexed { idx, stop ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${stop.stopSequence}. ${stop.stopName} (${stop.waitingCount} waiting)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                IconButton(
                                    onClick = { onReorderStop(route, stops, idx, true) },
                                    enabled = idx > 0
                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up") }
                                IconButton(
                                    onClick = { onReorderStop(route, stops, idx, false) },
                                    enabled = idx < routeStops.lastIndex
                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move down") }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { stopTargetRoute = route },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add Stop to ${route.routeCode}")
                    }
                }
            }
        }
    }

    if (showAddBus) {
        var code by remember { mutableStateOf("UAJK-B02") }
        var reg by remember { mutableStateOf("AJK-5012") }
        var cap by remember { mutableStateOf("40") }
        var section by remember { mutableStateOf(BusSection.BOYS) }
        var selectedRouteId by remember { mutableStateOf(routes.firstOrNull()?.id) }
        var selectedDriver by remember { mutableStateOf(drivers.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { showAddBus = false },
            title = { Text("Add University Bus") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Bus Code (e.g., UAJK-B02)") }, singleLine = true)
                    OutlinedTextField(value = reg, onValueChange = { reg = it }, label = { Text("Registration Plate") }, singleLine = true)
                    OutlinedTextField(value = cap, onValueChange = { cap = it.filter { c -> c.isDigit() } }, label = { Text("Seating Capacity") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BusSection.entries.forEach { sec ->
                            FilterChip(selected = section == sec, onClick = { section = sec }, label = { Text(sec.raw) })
                        }
                    }
                    if (routes.isNotEmpty()) {
                        Text("Assign Route:", style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            routes.forEach { r ->
                                FilterChip(selected = selectedRouteId == r.id, onClick = { selectedRouteId = r.id }, label = { Text(r.routeCode) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveBus(null, code, reg, cap.toLongOrNull() ?: 40L, section, selectedRouteId, selectedDriver, BusStatus.ON_TIME)
                    showAddBus = false
                }) { Text("Save Bus") }
            },
            dismissButton = { TextButton(onClick = { showAddBus = false }) { Text("Cancel") } }
        )
    }

    if (showAddRoute) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var mins by remember { mutableStateOf("35") }
        var dist by remember { mutableStateOf("12.0") }
        var section by remember { mutableStateOf(BusSection.BOYS) }

        AlertDialog(
            onDismissRequest = { showAddRoute = false },
            title = { Text("Create Bus Route") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Route Code (e.g., R-03B)") }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Route Name") }, singleLine = true)
                    OutlinedTextField(value = mins, onValueChange = { mins = it.filter { c -> c.isDigit() } }, label = { Text("Est. Duration (min)") }, singleLine = true)
                    OutlinedTextField(value = dist, onValueChange = { dist = it }, label = { Text("Distance (km)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BusSection.entries.forEach { sec ->
                            FilterChip(selected = section == sec, onClick = { section = sec }, label = { Text(sec.raw) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateRoute(name, code, section, mins.toLongOrNull() ?: 30L, dist.toDoubleOrNull() ?: 10.0)
                        showAddRoute = false
                    },
                    enabled = name.isNotBlank() && code.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAddRoute = false }) { Text("Cancel") } }
        )
    }

    stopTargetRoute?.let { targetRoute ->
        var stopName by remember { mutableStateOf("") }
        var latText by remember { mutableStateOf("34.3690") }
        var lngText by remember { mutableStateOf("73.4715") }
        var landmark by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { stopTargetRoute = null },
            title = { Text("Add Stop to ${targetRoute.routeCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = stopName, onValueChange = { stopName = it }, label = { Text("Stop Name") }, singleLine = true)
                    OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Latitude") }, singleLine = true)
                    OutlinedTextField(value = lngText, onValueChange = { lngText = it }, label = { Text("Longitude") }, singleLine = true)
                    OutlinedTextField(value = landmark, onValueChange = { landmark = it }, label = { Text("Landmark (Optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddStop(targetRoute, stopName, latText.toDoubleOrNull() ?: 34.37, lngText.toDoubleOrNull() ?: 73.47, landmark)
                        stopTargetRoute = null
                    },
                    enabled = stopName.isNotBlank()
                ) { Text("Add Stop") }
            },
            dismissButton = { TextButton(onClick = { stopTargetRoute = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AdminSchedulesAndDriversTab(
    users: List<UniUser>,
    roleGrants: List<RoleGrant>,
    buses: List<Bus>,
    routes: List<BusRoute>,
    trips: List<Trip>,
    onProvisionStaff: (String, UserRole, String, String, String?) -> Unit,
    onUpdateUserAccount: (UniUser, UserRole, String, String?) -> Unit,
    onScheduleTrip: (Bus, UniUser, BusRoute, String, String, List<Trip>) -> Unit,
    onCancelTrip: (Trip) -> Unit
) {
    val driversAndAdmins = remember(users) {
        users.filter { it.role == UserRole.DRIVER.raw || it.role == UserRole.ADMIN.raw }
    }
    var showGrantDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Daily Trip Scheduling", style = MaterialTheme.typography.titleLarge)
            Button(
                onClick = { showScheduleDialog = true },
                enabled = buses.isNotEmpty() && routes.isNotEmpty() && driversAndAdmins.isNotEmpty(),
                modifier = Modifier.testTag("admin_schedule_trip_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Schedule")
            }
        }

        trips.forEach { trip ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${trip.busCode} • ${trip.scheduledDeparture} (${trip.tripDate})", style = MaterialTheme.typography.titleMedium)
                        Text("${trip.routeName} • Driver: ${trip.driverName}", style = MaterialTheme.typography.bodySmall)
                        TripAndBusStatusBadge(
                            tripStatus = trip.tripStatus,
                            busStatus = "on_time",
                            availableSeats = trip.availableSeats,
                            delayMinutes = trip.delayMinutes
                        )
                    }
                    if (trip.tripStatus in listOf(TripStatus.SCHEDULED.raw, TripStatus.ACTIVE.raw)) {
                        IconButton(onClick = { onCancelTrip(trip) }) {
                            Icon(Icons.Default.Cancel, contentDescription = "Cancel trip", tint = StatusError)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Drivers & Staff Provisioning", style = MaterialTheme.typography.titleLarge)
            OutlinedButton(onClick = { showGrantDialog = true }, modifier = Modifier.testTag("admin_provision_driver_button")) {
                Text("Authorize Email")
            }
        }

        if (roleGrants.isNotEmpty()) {
            Text("Pre-Authorized Emails (${roleGrants.size})", style = MaterialTheme.typography.labelLarge)
            roleGrants.forEach { grant ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "${grant.email} -> ${grant.role.uppercase()} (${grant.fullName}, ${grant.identifier})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        Text("Registered Users (${users.size})", style = MaterialTheme.typography.titleMedium)
        users.forEach { u ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${u.fullName} (${u.identifier})", style = MaterialTheme.typography.titleSmall)
                        Text("${u.email} • Role: ${u.role.uppercase()} • ${u.accountStatus}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            val nextRole = if (u.role == UserRole.DRIVER.raw) UserRole.STUDENT else UserRole.DRIVER
                            onUpdateUserAccount(u, nextRole, u.accountStatus, buses.firstOrNull()?.id)
                        }) {
                            Text(if (u.role == UserRole.DRIVER.raw) "Set Student" else "Set Driver")
                        }
                        TextButton(onClick = {
                            val nextStatus = if (u.accountStatus == "active") "inactive" else "active"
                            onUpdateUserAccount(u, UserRole.fromRaw(u.role), nextStatus, u.assignedBusId)
                        }) {
                            Text(if (u.accountStatus == "active") "Disable" else "Enable")
                        }
                    }
                }
            }
        }
    }

    if (showGrantDialog) {
        var email by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var empId by remember { mutableStateOf("DRV-102") }
        var role by remember { mutableStateOf(UserRole.DRIVER) }

        AlertDialog(
            onDismissRequest = { showGrantDialog = false },
            title = { Text("Authorize Driver / Admin Email") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google Email") }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                    OutlinedTextField(value = empId, onValueChange = { empId = it }, label = { Text("Employee ID") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = role == UserRole.DRIVER, onClick = { role = UserRole.DRIVER }, label = { Text("Driver") })
                        FilterChip(selected = role == UserRole.ADMIN, onClick = { role = UserRole.ADMIN }, label = { Text("Admin") })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onProvisionStaff(email, role, name, empId, buses.firstOrNull()?.id)
                        showGrantDialog = false
                    },
                    enabled = email.contains("@") && name.isNotBlank()
                ) { Text("Authorize") }
            },
            dismissButton = { TextButton(onClick = { showGrantDialog = false }) { Text("Cancel") } }
        )
    }

    if (showScheduleDialog) {
        var selectedBus by remember { mutableStateOf(buses.first()) }
        var selectedDriver by remember { mutableStateOf(driversAndAdmins.first()) }
        var selectedRoute by remember { mutableStateOf(routes.first()) }
        var depTime by remember { mutableStateOf("08:30 AM") }
        val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule Daily Trip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bus:", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        buses.forEach { b ->
                            FilterChip(selected = selectedBus.id == b.id, onClick = { selectedBus = b }, label = { Text(b.busCode) })
                        }
                    }
                    Text("Driver:", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        driversAndAdmins.forEach { d ->
                            FilterChip(selected = selectedDriver.userId == d.userId, onClick = { selectedDriver = d }, label = { Text(d.fullName) })
                        }
                    }
                    Text("Route:", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        routes.forEach { r ->
                            FilterChip(selected = selectedRoute.id == r.id, onClick = { selectedRoute = r }, label = { Text(r.routeCode) })
                        }
                    }
                    OutlinedTextField(value = depTime, onValueChange = { depTime = it }, label = { Text("Departure Time (e.g., 08:30 AM)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onScheduleTrip(selectedBus, selectedDriver, selectedRoute, depTime, today, trips)
                    showScheduleDialog = false
                }) { Text("Create Schedule") }
            },
            dismissButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AdminAlertsWaitlistReportsTab(
    buses: List<Bus>,
    routes: List<BusRoute>,
    stops: List<BusStop>,
    trips: List<Trip>,
    notifications: List<TransportNotification>,
    waitlistEntries: List<WaitingListEntry>,
    helplines: List<Helpline>,
    onAcknowledgeAlert: (String) -> Unit,
    onPublishNotice: (String, String, String, String, String?) -> Unit,
    onAddHelpline: (String, String, String) -> Unit
) {
    var showNoticeDialog by remember { mutableStateOf(false) }
    var showHelplineDialog by remember { mutableStateOf(false) }

    val activeWaitlist = remember(waitlistEntries) { waitlistEntries.filter { it.active } }
    val delayedTripsCount = trips.count { it.delayMinutes > 0L }
    val completedTripsCount = trips.count { it.tripStatus == TripStatus.COMPLETED.raw }
    val totalSeatsCap = buses.sumOf { it.capacity }.coerceAtLeast(1L)
    val totalAvailSeats = buses.sumOf { it.availableSeats }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Operational Reports Summary
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Daily Transport Operations Report", style = MaterialTheme.typography.titleMedium)
                Text("Total Trips: ${trips.size} • Completed: $completedTripsCount • Delayed: $delayedTripsCount", style = MaterialTheme.typography.bodySmall)
                Text("Fleet Free Seats: $totalAvailSeats / $totalSeatsCap", style = MaterialTheme.typography.bodySmall)
                Text("Active Waiting-List Demand: ${activeWaitlist.size} students", style = MaterialTheme.typography.bodySmall)
                val highDemandStops = stops.filter { it.waitingCount > 0L }.sortedByDescending { it.waitingCount }.take(3)
                if (highDemandStops.isNotEmpty()) {
                    Text(
                        "Top Demand Stops: ${highDemandStops.joinToString { "${it.stopName} (${it.waitingCount})" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Route Utilization Chart (Compose Canvas)
        if (routes.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Stop Demand & Waiting Distribution", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    val topStops = stops.sortedByDescending { it.waitingCount }.take(5)
                    val maxWait = (topStops.maxOfOrNull { it.waitingCount } ?: 1L).coerceAtLeast(1L).toFloat()
                    val barColor = MaterialTheme.colorScheme.primary
                    topStops.forEach { stop ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stop.stopName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.45f), maxLines = 1)
                            Canvas(modifier = Modifier.weight(0.45f).height(14.dp)) {
                                val fraction = stop.waitingCount.toFloat() / maxWait
                                drawRoundRect(
                                    color = barColor.copy(alpha = 0.2f),
                                    size = size,
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width * fraction.coerceIn(0.05f, 1f), size.height),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                            Text(
                                "${stop.waitingCount}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { showNoticeDialog = true }, modifier = Modifier.weight(1f).testTag("admin_publish_notice_button")) {
                Text("Publish Notice")
            }
            OutlinedButton(onClick = { showHelplineDialog = true }, modifier = Modifier.weight(1f).testTag("admin_add_helpline_button")) {
                Text("Add Helpline")
            }
        }

        // Alerts & Driver Reports
        Text("Alerts & Breakdown Reports (${notifications.size})", style = MaterialTheme.typography.titleLarge)
        notifications.forEach { n ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(n.title, style = MaterialTheme.typography.titleSmall)
                        Text(n.message, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${n.notificationType.uppercase()} • ${formatTimestampShort(n.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!n.acknowledged) {
                        IconButton(onClick = { onAcknowledgeAlert(n.id) }) {
                            Icon(Icons.Default.Check, contentDescription = "Acknowledge alert", tint = StatusSuccess)
                        }
                    }
                }
            }
        }

        // Helplines list
        Text("Active Helplines (${helplines.size})", style = MaterialTheme.typography.titleMedium)
        helplines.forEach { h ->
            Text("• ${h.department} (${h.contactName}): ${h.contactNumber}", style = MaterialTheme.typography.bodySmall)
        }
    }

    if (showNoticeDialog) {
        var title by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("students") }
        AlertDialog(
            onDismissRequest = { showNoticeDialog = false },
            title = { Text("Publish Transport Notice") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("all", "students", "drivers").forEach { t ->
                            FilterChip(selected = target == t, onClick = { target = t }, label = { Text(t.uppercase()) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Message") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPublishNotice(target, "notice", title, message, null)
                        showNoticeDialog = false
                    },
                    enabled = title.length >= 2 && message.length >= 2
                ) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showNoticeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showHelplineDialog) {
        var dept by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("+92-5822-") }
        AlertDialog(
            onDismissRequest = { showHelplineDialog = false },
            title = { Text("Add Helpline Contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Department") }, singleLine = true)
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Person") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddHelpline(dept, contact, phone)
                        showHelplineDialog = false
                    },
                    enabled = dept.isNotBlank() && contact.isNotBlank() && phone.length >= 5
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showHelplineDialog = false }) { Text("Cancel") } }
        )
    }
}
