package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusSection
import com.example.data.model.BusStatus
import com.example.data.model.BusStop
import com.example.data.model.Helpline
import com.example.data.model.RoleGrant
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.UiState
import com.example.data.model.UniUser
import com.example.data.model.UserRole
import com.example.data.model.WaitingListEntry
import com.example.data.repository.TransportRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val transportRepo: TransportRepository,
    private val currentUserId: String
) : ViewModel() {

    val usersState: StateFlow<UiState<List<UniUser>>> = transportRepo.observeAllUsersAdmin()
        .map<List<UniUser>, UiState<List<UniUser>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load users")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val roleGrantsState: StateFlow<UiState<List<RoleGrant>>> = transportRepo.observeRoleGrantsAdmin()
        .map<List<RoleGrant>, UiState<List<RoleGrant>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load role grants")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val busesState: StateFlow<UiState<List<Bus>>> = transportRepo.observeAllBusesAdmin()
        .map<List<Bus>, UiState<List<Bus>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load buses")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val routesState: StateFlow<UiState<List<BusRoute>>> = transportRepo.observeAllRoutesAdmin()
        .map<List<BusRoute>, UiState<List<BusRoute>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load routes")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val stopsState: StateFlow<UiState<List<BusStop>>> = transportRepo.observeAllStops()
        .map<List<BusStop>, UiState<List<BusStop>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load stops")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tripsState: StateFlow<UiState<List<Trip>>> = transportRepo.observeAllTripsAdmin()
        .map<List<Trip>, UiState<List<Trip>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load trips")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<TransportNotification>>> = transportRepo.observeAllNotificationsAdmin()
        .map<List<TransportNotification>, UiState<List<TransportNotification>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load alerts")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val waitlistState: StateFlow<UiState<List<WaitingListEntry>>> = transportRepo.observeAllWaitingListAdmin()
        .map<List<WaitingListEntry>, UiState<List<WaitingListEntry>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load waiting lists")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val helplinesState: StateFlow<UiState<List<Helpline>>> = transportRepo.observeActiveHelplines()
        .map<List<Helpline>, UiState<List<Helpline>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load helplines")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun seedSampleData() {
        viewModelScope.launch {
            _isBusy.value = true
            transportRepo.seedUajkSampleTransportData()
                .onSuccess { _feedback.value = "Loaded UAJK Muzaffarabad pilot sample data." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to seed sample data" }
            _isBusy.value = false
        }
    }

    fun saveBus(
        existingId: String?,
        busCode: String,
        registration: String,
        capacity: Long,
        section: BusSection,
        routeId: String?,
        driver: UniUser?,
        status: BusStatus
    ) {
        viewModelScope.launch {
            transportRepo.saveBus(
                existingId = existingId,
                busCode = busCode,
                registrationNumber = registration,
                capacity = capacity,
                section = section,
                assignedRouteId = routeId,
                assignedDriverId = driver?.userId,
                assignedDriverName = driver?.fullName,
                status = status
            ).onSuccess { _feedback.value = "Bus saved." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to save bus" }
        }
    }

    fun deactivateBus(bus: Bus, trips: List<Trip>) {
        viewModelScope.launch {
            transportRepo.deactivateBusSafely(bus, trips)
                .onSuccess { _feedback.value = "${bus.busCode} marked inactive safely." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Deactivation failed" }
        }
    }

    fun createRoute(name: String, code: String, section: BusSection, durationMins: Long, distanceKm: Double) {
        viewModelScope.launch {
            transportRepo.createRoute(name, code, section, durationMins, distanceKm)
                .onSuccess { _feedback.value = "Route $code created." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to create route" }
        }
    }

    fun toggleRouteActive(route: BusRoute) {
        viewModelScope.launch {
            transportRepo.toggleRouteActive(route)
                .onSuccess { _feedback.value = "Route status updated." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update route" }
        }
    }

    fun addStop(route: BusRoute, name: String, lat: Double, lng: Double, landmark: String?) {
        viewModelScope.launch {
            transportRepo.addStopToRoute(route, name, lat, lng, landmark)
                .onSuccess { _feedback.value = "Stop '$name' added to ${route.routeCode}." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to add stop" }
        }
    }

    fun reorderStop(route: BusRoute, stops: List<BusStop>, index: Int, moveUp: Boolean) {
        viewModelScope.launch {
            transportRepo.moveStopOrder(route, stops, index, moveUp)
                .onFailure { _feedback.value = it.localizedMessage ?: "Reorder failed" }
        }
    }

    fun provisionStaffEmail(email: String, role: UserRole, fullName: String, employeeId: String, busId: String?) {
        viewModelScope.launch {
            transportRepo.createRoleGrant(email, role, fullName, employeeId, busId)
                .onSuccess { _feedback.value = "Pre-authorized $email as ${role.raw}." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to pre-authorize user" }
        }
    }

    fun updateUserAccount(user: UniUser, role: UserRole, status: String, busId: String?) {
        viewModelScope.launch {
            transportRepo.updateUserRoleAndStatus(user, role, status, busId)
                .onSuccess { _feedback.value = "Updated ${user.fullName}." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update user" }
        }
    }

    fun scheduleTrip(
        bus: Bus,
        driver: UniUser,
        route: BusRoute,
        departureTime: String,
        tripDate: String,
        existingTrips: List<Trip>
    ) {
        viewModelScope.launch {
            transportRepo.scheduleTrip(bus, driver, route, departureTime, tripDate, existingTrips)
                .onSuccess { _feedback.value = "Scheduled ${bus.busCode} at $departureTime." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Scheduling failed" }
        }
    }

    fun cancelTrip(trip: Trip) {
        viewModelScope.launch {
            transportRepo.cancelTrip(trip)
                .onSuccess { _feedback.value = "Trip cancelled and students notified." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to cancel trip" }
        }
    }

    fun acknowledgeAlert(notificationId: String) {
        viewModelScope.launch {
            transportRepo.acknowledgeNotification(notificationId)
                .onSuccess { _feedback.value = "Alert acknowledged." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to acknowledge" }
        }
    }

    fun publishNotice(targetGroup: String, type: String, title: String, message: String, routeId: String?) {
        viewModelScope.launch {
            transportRepo.publishNotice(targetGroup, type, title, message, routeId)
                .onSuccess { _feedback.value = "Notice published." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to publish notice" }
        }
    }

    fun addHelpline(department: String, contactName: String, contactNumber: String) {
        viewModelScope.launch {
            transportRepo.addHelpline(department, contactName, contactNumber)
                .onSuccess { _feedback.value = "Helpline added." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to add helpline" }
        }
    }
}
