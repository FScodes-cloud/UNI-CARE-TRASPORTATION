package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CachedBusLocation
import com.example.data.local.TransitCacheStore
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusSection
import com.example.data.model.BusStop
import com.example.data.model.ChatLog
import com.example.data.model.Helpline
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.UiState
import com.example.data.model.UniUser
import com.example.data.model.WaitingListEntry
import com.example.data.remote.EtaEstimate
import com.example.data.remote.RoutingAndDelayPredictor
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.TransportRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class StudentViewModel(
    private val transportRepo: TransportRepository,
    private val authRepo: AuthRepository,
    private val aiRepo: AiAssistantRepository,
    private val cacheStore: TransitCacheStore,
    private val currentUserId: String
) : ViewModel() {

    val routesState: StateFlow<UiState<List<BusRoute>>> = transportRepo.observeActiveRoutes()
        .map<List<BusRoute>, UiState<List<BusRoute>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load routes")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val stopsState: StateFlow<UiState<List<BusStop>>> = transportRepo.observeAllStops()
        .map<List<BusStop>, UiState<List<BusStop>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load stops")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val busesState: StateFlow<UiState<List<Bus>>> = transportRepo.observeActiveBuses()
        .map<List<Bus>, UiState<List<Bus>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load buses")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tripsState: StateFlow<UiState<List<Trip>>> = transportRepo.observeVisibleTrips()
        .map<List<Trip>, UiState<List<Trip>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load today's trips")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<TransportNotification>>> = transportRepo.observeStudentNotifications()
        .map<List<TransportNotification>, UiState<List<TransportNotification>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load alerts")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myWaitlistState: StateFlow<UiState<List<WaitingListEntry>>> = transportRepo.observeMyWaitingList(currentUserId)
        .map<List<WaitingListEntry>, UiState<List<WaitingListEntry>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load waiting list")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val helplinesState: StateFlow<UiState<List<Helpline>>> = transportRepo.observeActiveHelplines()
        .map<List<Helpline>, UiState<List<Helpline>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load helplines")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val chatLogsState: StateFlow<UiState<List<ChatLog>>> = aiRepo.observeChatLogs(currentUserId)
        .map<List<ChatLog>, UiState<List<ChatLog>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load chat history")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cachedLocation: StateFlow<CachedBusLocation?> = cacheStore.cachedLocation
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _selectedBusId = MutableStateFlow<String?>(null)
    val selectedBusId: StateFlow<String?> = _selectedBusId.asStateFlow()

    private val _etaToStop = MutableStateFlow<EtaEstimate?>(null)
    val etaToStop: StateFlow<EtaEstimate?> = _etaToStop.asStateFlow()

    private val _etaToUniversity = MutableStateFlow<EtaEstimate?>(null)
    val etaToUniversity: StateFlow<EtaEstimate?> = _etaToUniversity.asStateFlow()

    private val _demoModeEnabled = MutableStateFlow(false)
    val demoModeEnabled: StateFlow<Boolean> = _demoModeEnabled.asStateFlow()

    private val _demoStepIndex = MutableStateFlow(0)
    val demoStepIndex: StateFlow<Int> = _demoStepIndex.asStateFlow()

    private val _streamingAiReply = MutableStateFlow<String?>(null)
    val streamingAiReply: StateFlow<String?> = _streamingAiReply.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun selectBusForTracking(busId: String) {
        _selectedBusId.value = busId
    }

    fun setDemoMode(enabled: Boolean) {
        _demoModeEnabled.value = enabled
        if (!enabled) _demoStepIndex.value = 0
    }

    fun advanceDemoStep(maxStops: Int) {
        if (maxStops > 0) {
            _demoStepIndex.value = (_demoStepIndex.value + 1) % maxStops
        }
    }

    fun updateSectionAndRoute(section: BusSection, routeId: String?, stopId: String?) {
        viewModelScope.launch {
            cacheStore.savePreferredSection(section.raw)
            authRepo.updateStudentSelection(section, routeId, stopId)
                .onSuccess { _statusBanner.value = "Route preferences updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save selection" }
        }
    }

    fun refreshEtas(
        busLat: Double,
        busLng: Double,
        pickupStop: BusStop?,
        universityStop: BusStop?,
        reportedDelayMinutes: Int
    ) {
        viewModelScope.launch {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            if (pickupStop != null) {
                _etaToStop.value = RoutingAndDelayPredictor.estimateEta(
                    fromLat = busLat,
                    fromLng = busLng,
                    toLat = pickupStop.latitude,
                    toLng = pickupStop.longitude,
                    reportedDelayMinutes = reportedDelayMinutes,
                    hourOfDay = hour
                )
            }
            if (universityStop != null) {
                _etaToUniversity.value = RoutingAndDelayPredictor.estimateEta(
                    fromLat = busLat,
                    fromLng = busLng,
                    toLat = universityStop.latitude,
                    toLng = universityStop.longitude,
                    reportedDelayMinutes = reportedDelayMinutes,
                    hourOfDay = hour
                )
            }
        }
    }

    fun joinWaitingList(user: UniUser, route: BusRoute, stop: BusStop) {
        viewModelScope.launch {
            transportRepo.joinWaitingList(user, route, stop)
                .onSuccess { _statusBanner.value = "Added to waiting list for ${stop.stopName}." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to join waiting list" }
        }
    }

    fun leaveWaitingList(entry: WaitingListEntry) {
        viewModelScope.launch {
            transportRepo.leaveWaitingList(entry)
                .onSuccess { _statusBanner.value = "Removed from ${entry.stopName} waiting list." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to leave waiting list" }
        }
    }

    fun sendAiQuestion(
        question: String,
        section: String,
        selectedRoute: BusRoute?,
        selectedStop: BusStop?,
        routes: List<BusRoute>,
        stops: List<BusStop>,
        buses: List<Bus>,
        trips: List<Trip>,
        notifications: List<TransportNotification>,
        helplines: List<Helpline>
    ) {
        if (_isAiLoading.value) return
        viewModelScope.launch {
            _isAiLoading.value = true
            _streamingAiReply.value = ""
            val etaInfo = buildString {
                _etaToStop.value?.let { append("To your stop: ~${it.estimatedMinutes} min (${it.distanceKm} km via ${it.sourceLabel}). ") }
                _etaToUniversity.value?.let { append("To university: ~${it.estimatedMinutes} min (${it.distanceKm} km).") }
            }.takeIf { it.isNotBlank() }

            val contextText = aiRepo.buildGroundedTransportContext(
                section = section,
                selectedRoute = selectedRoute,
                selectedStop = selectedStop,
                routes = routes,
                stops = stops,
                buses = buses,
                trips = trips,
                notifications = notifications,
                helplines = helplines,
                etaSummary = etaInfo
            )
            aiRepo.askTransportAssistant(
                question = question,
                groundedContext = contextText,
                routeContextId = selectedRoute?.id,
                onStreamingChunk = { partial -> _streamingAiReply.value = partial }
            ).onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "AI Assistant unavailable right now."
            }
            _streamingAiReply.value = null
            _isAiLoading.value = false
        }
    }

    fun updateProfile(fullName: String, rollNumber: String, phone: String?) {
        viewModelScope.launch {
            authRepo.updateOwnProfile(fullName, rollNumber, phone)
                .onSuccess { _statusBanner.value = "Profile updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Profile update failed" }
        }
    }
}
