package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PortalType(val label: String, val subtitle: String) {
    STUDENT("Student Portal", "Track buses, seats, waitlists & AI help"),
    DRIVER("Driver Portal", "Trip control, live GPS & seat updates"),
    ADMIN("Admin Portal", "Fleet, routes, drivers, schedules & alerts")
}

enum class UserRole(val raw: String) {
    STUDENT("student"),
    DRIVER("driver"),
    ADMIN("admin");

    companion object {
        fun fromRaw(value: String?): UserRole =
            entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: STUDENT
    }
}

enum class BusSection(val raw: String) {
    BOYS("Boys"),
    GIRLS("Girls");

    companion object {
        fun fromRaw(value: String?): BusSection =
            entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: BOYS
    }
}

enum class BusStatus(val raw: String, val label: String) {
    ON_TIME("on_time", "On Time"),
    DELAYED("delayed", "Delayed"),
    FULL("full", "Full"),
    UNAVAILABLE("unavailable", "Unavailable"),
    INACTIVE("inactive", "Inactive");

    companion object {
        fun fromRaw(value: String?): BusStatus =
            entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: ON_TIME
    }
}

enum class TripStatus(val raw: String, val label: String) {
    SCHEDULED("scheduled", "Not Started"),
    ACTIVE("active", "Running"),
    COMPLETED("completed", "Completed"),
    CANCELLED("cancelled", "Cancelled"),
    UNAVAILABLE("unavailable", "Unavailable");

    companion object {
        fun fromRaw(value: String?): TripStatus =
            entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: SCHEDULED
    }
}

enum class ProblemCategory(val rawType: String, val label: String) {
    TRAFFIC_DELAY("delay", "Traffic Delay"),
    BREAKDOWN("breakdown", "Bus Breakdown"),
    ROAD_BLOCKAGE("road_blockage", "Road Blockage"),
    ROUTE_PROBLEM("route_problem", "Route Problem"),
    OTHER("other", "Other Transport Issue")
}

@Keep
@IgnoreExtraProperties
data class UniUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val identifier: String = "",
    val email: String = "",
    val role: String = UserRole.STUDENT.raw,
    val accountStatus: String = "active",
    val section: String = BusSection.BOYS.raw,
    val selectedRouteId: String? = null,
    val selectedStopId: String? = null,
    val assignedBusId: String? = null,
    val phone: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoleGrant(
    @DocumentId val id: String = "",
    val email: String = "",
    val role: String = UserRole.DRIVER.raw,
    val fullName: String = "",
    val identifier: String = "",
    val assignedBusId: String? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Bus(
    @DocumentId val id: String = "",
    val busCode: String = "",
    val registrationNumber: String = "",
    val capacity: Long = 40L,
    val availableSeats: Long = 40L,
    val section: String = BusSection.BOYS.raw,
    val assignedRouteId: String? = null,
    val assignedDriverId: String? = null,
    val assignedDriverName: String? = null,
    val status: String = BusStatus.ON_TIME.raw,
    val currentTripId: String? = null,
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val lastLocationAccuracy: Double? = null,
    val lastLocationAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusRoute(
    @DocumentId val id: String = "",
    val routeName: String = "",
    val routeCode: String = "",
    val section: String = BusSection.BOYS.raw,
    val active: Boolean = true,
    val orderedStopIds: List<String> = emptyList(),
    val estimatedDurationMinutes: Long = 30L,
    val distanceKm: Double = 10.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusStop(
    @DocumentId val id: String = "",
    val stopName: String = "",
    val latitude: Double = 34.3700,
    val longitude: Double = 73.4711,
    val routeId: String = "",
    val stopSequence: Long = 0L,
    val landmark: String? = null,
    val waitingCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Trip(
    @DocumentId val id: String = "",
    val busId: String = "",
    val busCode: String = "",
    val registrationNumber: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val routeId: String = "",
    val routeName: String = "",
    val section: String = BusSection.BOYS.raw,
    val scheduledDeparture: String = "",
    val tripDate: String = "",
    val actualDeparture: Timestamp? = null,
    val actualArrival: Timestamp? = null,
    val tripStatus: String = TripStatus.SCHEDULED.raw,
    val predictedArrival: String? = null,
    val delayMinutes: Long = 0L,
    val delayReason: String? = null,
    val totalSeats: Long = 40L,
    val availableSeats: Long = 40L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationUpdate(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val busId: String = "",
    val driverId: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracy: Double = 0.0,
    val speedKmh: Double? = null,
    @ServerTimestamp val timestamp: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransportNotification(
    @DocumentId val id: String = "",
    val targetGroup: String = "all",
    val recipientId: String? = null,
    val routeId: String? = null,
    val tripId: String? = null,
    val busId: String? = null,
    val driverId: String? = null,
    val notificationType: String = "notice",
    val title: String = "",
    val message: String = "",
    val acknowledged: Boolean = false,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WaitingListEntry(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentRollNumber: String = "",
    val routeId: String = "",
    val routeName: String = "",
    val stopId: String = "",
    val stopName: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val question: String = "",
    val answer: String = "",
    val routeContextId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Helpline(
    @DocumentId val id: String = "",
    val department: String = "",
    val contactName: String = "",
    val contactNumber: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
