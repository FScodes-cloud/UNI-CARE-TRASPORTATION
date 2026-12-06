package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusStop
import com.example.data.model.ProblemCategory
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.UiState
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.TransportRepository
import com.example.service.BusLocationService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DriverViewModel(
    private val transportRepo: TransportRepository,
    private val aiRepo: AiAssistantRepository,
    private val currentUserId: String
) : ViewModel() {

    val driverTripsState: StateFlow<UiState<List<Trip>>> = transportRepo.observeDriverTrips(currentUserId)
        .map<List<Trip>, UiState<List<Trip>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load driver trips")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val busesState: StateFlow<UiState<List<Bus>>> = transportRepo.observeActiveBuses()
        .map<List<Bus>, UiState<List<Bus>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load buses")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val routesState: StateFlow<UiState<List<BusRoute>>> = transportRepo.observeActiveRoutes()
        .map<List<BusRoute>, UiState<List<BusRoute>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load routes")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val stopsState: StateFlow<UiState<List<BusStop>>> = transportRepo.observeAllStops()
        .map<List<BusStop>, UiState<List<BusStop>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load stops")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val driverNotificationsState: StateFlow<UiState<List<TransportNotification>>> =
        transportRepo.observeDriverNotifications()
            .map<List<TransportNotification>, UiState<List<TransportNotification>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.message ?: "Failed to load notifications")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val trackingStatus = BusLocationService.trackingState

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun startTrip(context: Context, trip: Trip) {
        viewModelScope.launch {
            _isBusy.value = true
            transportRepo.startTrip(trip)
                .onSuccess {
                    BusLocationService.start(context, trip.id, trip.busId, trip.busCode)
                    _statusMessage.value = "Trip started. Live GPS sharing active."
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Unable to start trip"
                }
            _isBusy.value = false
        }
    }

    fun endTrip(context: Context, trip: Trip) {
        viewModelScope.launch {
            _isBusy.value = true
            BusLocationService.stop(context)
            transportRepo.endTrip(trip)
                .onSuccess {
                    _statusMessage.value = "Trip completed and GPS sharing stopped."
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Unable to end trip"
                }
            _isBusy.value = false
        }
    }

    fun updateSeats(bus: Bus, trip: Trip?, newSeats: Long) {
        viewModelScope.launch {
            transportRepo.updateAvailableSeats(bus, trip, newSeats)
                .onSuccess { _statusMessage.value = "Seats updated to $newSeats / ${bus.capacity}." }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Seat update failed" }
        }
    }

    fun reportProblem(
        context: Context,
        trip: Trip,
        category: ProblemCategory,
        description: String,
        delayMinutes: Long
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val aiMessage = aiRepo.generateSmartAlertExplanation(
                busCode = trip.busCode,
                routeName = trip.routeName,
                delayMinutes = delayMinutes,
                driverReportedReason = "${category.label}: $description"
            )
            if (category == ProblemCategory.BREAKDOWN) {
                BusLocationService.stop(context)
            }
            transportRepo.reportDriverProblem(trip, category, description, delayMinutes, aiMessage)
                .onSuccess {
                    _statusMessage.value = "Issue reported to Transport Office & students."
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Problem report failed"
                }
            _isBusy.value = false
        }
    }
}
