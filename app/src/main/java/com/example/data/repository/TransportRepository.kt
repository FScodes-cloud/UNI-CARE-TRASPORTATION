package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.extractRootFirestoreError
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusSection
import com.example.data.model.BusStatus
import com.example.data.model.BusStop
import com.example.data.model.Helpline
import com.example.data.model.LocationUpdate
import com.example.data.model.ProblemCategory
import com.example.data.model.RoleGrant
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.example.data.model.TripStatus
import com.example.data.model.UniUser
import com.example.data.model.UserRole
import com.example.data.model.WaitingListEntry
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    private fun todayDateStr(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // --- Real-time Streams (aligned 1:1 with firestore.rules allow list) ---

    fun observeActiveRoutes(): Flow<List<BusRoute>> =
        db.collection("routes")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(BusRoute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.routeCode }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "routes")
                throw root
            }

    fun observeAllRoutesAdmin(): Flow<List<BusRoute>> =
        db.collection("routes")
            .snapshots()
            .map { snap ->
                snap.toObjects(BusRoute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.routeCode }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "routes")
                throw root
            }

    fun observeAllStops(): Flow<List<BusStop>> =
        db.collection("stops")
            .snapshots()
            .map { snap ->
                snap.toObjects(BusStop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.stopSequence }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "stops")
                throw root
            }

    fun observeActiveBuses(): Flow<List<Bus>> =
        db.collection("buses")
            .whereIn("status", listOf("on_time", "delayed", "full", "unavailable"))
            .snapshots()
            .map { snap ->
                snap.toObjects(Bus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.busCode }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "buses")
                throw root
            }

    fun observeAllBusesAdmin(): Flow<List<Bus>> =
        db.collection("buses")
            .snapshots()
            .map { snap ->
                snap.toObjects(Bus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.busCode }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "buses")
                throw root
            }

    fun observeVisibleTrips(): Flow<List<Trip>> =
        db.collection("trips")
            .whereIn("tripStatus", listOf("scheduled", "active", "completed", "unavailable"))
            .snapshots()
            .map { snap ->
                snap.toObjects(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.scheduledDeparture }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "trips")
                throw root
            }

    fun observeDriverTrips(driverId: String): Flow<List<Trip>> =
        db.collection("trips")
            .whereEqualTo("driverId", driverId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.scheduledDeparture }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "trips")
                throw root
            }

    fun observeAllTripsAdmin(): Flow<List<Trip>> =
        db.collection("trips")
            .snapshots()
            .map { snap ->
                snap.toObjects(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "trips")
                throw root
            }

    fun observeTripLocationUpdates(tripId: String): Flow<List<LocationUpdate>> =
        db.collection("location_updates")
            .whereEqualTo("tripId", tripId)
            .snapshots()
            .map { snap ->
                snap.toObjects(LocationUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.timestamp ?: Timestamp(0, 0) }
                    .take(25)
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "location_updates")
                throw root
            }

    fun observeStudentNotifications(): Flow<List<TransportNotification>> =
        db.collection("notifications")
            .whereIn("targetGroup", listOf("all", "students", "route"))
            .snapshots()
            .map { snap ->
                snap.toObjects(TransportNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "notifications")
                throw root
            }

    fun observeDriverNotifications(): Flow<List<TransportNotification>> =
        db.collection("notifications")
            .whereIn("targetGroup", listOf("all", "drivers"))
            .snapshots()
            .map { snap ->
                snap.toObjects(TransportNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "notifications")
                throw root
            }

    fun observeAllNotificationsAdmin(): Flow<List<TransportNotification>> =
        db.collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(TransportNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "notifications")
                throw root
            }

    fun observeMyWaitingList(studentId: String): Flow<List<WaitingListEntry>> =
        db.collection("waiting_list_entries")
            .whereEqualTo("studentId", studentId)
            .snapshots()
            .map { snap ->
                snap.toObjects(WaitingListEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "waiting_list_entries")
                throw root
            }

    fun observeAllWaitingListAdmin(): Flow<List<WaitingListEntry>> =
        db.collection("waiting_list_entries")
            .snapshots()
            .map { snap ->
                snap.toObjects(WaitingListEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "waiting_list_entries")
                throw root
            }

    fun observeActiveHelplines(): Flow<List<Helpline>> =
        db.collection("helplines")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Helpline::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.department }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "helplines")
                throw root
            }

    fun observeAllUsersAdmin(): Flow<List<UniUser>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UniUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "users")
                throw root
            }

    fun observeRoleGrantsAdmin(): Flow<List<RoleGrant>> =
        db.collection("role_grants")
            .snapshots()
            .map { snap ->
                snap.toObjects(RoleGrant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "role_grants")
                throw root
            }

    // --- Student Waiting List Mutations ---

    suspend fun joinWaitingList(
        user: UniUser,
        route: BusRoute,
        stop: BusStop
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val entryId = "${uid}_${route.id}_${stop.id}"
        return try {
            requireUserId()
            val entryRef = db.collection("waiting_list_entries").document(entryId)
            val existing = entryRef.get().await()
            if (existing.exists() && existing.getBoolean("active") == true) {
                return Result.failure(IllegalStateException("You are already on the waiting list for ${stop.stopName}."))
            }
            val batch = db.batch()
            if (existing.exists()) {
                batch.update(
                    entryRef,
                    mapOf(
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    entryRef,
                    mapOf(
                        "studentId" to uid,
                        "studentName" to user.fullName,
                        "studentRollNumber" to user.identifier,
                        "routeId" to route.id,
                        "routeName" to route.routeName,
                        "stopId" to stop.id,
                        "stopName" to stop.stopName,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val stopRef = db.collection("stops").document(stop.id)
            batch.update(
                stopRef,
                mapOf(
                    "waitingCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "waiting_list_entries/$entryId")
            Result.failure(e)
        }
    }

    suspend fun leaveWaitingList(entry: WaitingListEntry): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "waiting_list_entries/${entry.id}"
        return try {
            requireUserId()
            check(entry.studentId == uid) { "Cannot modify another student's waiting list entry." }
            if (!entry.active) return Result.success(Unit)
            val batch = db.batch()
            batch.update(
                db.collection("waiting_list_entries").document(entry.id),
                mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("stops").document(entry.stopId),
                mapOf(
                    "waitingCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Driver Trip, Seat, GPS & Problem Reporting Mutations ---

    suspend fun startTrip(trip: Trip): Result<Unit> {
        val path = "trips/${trip.id}"
        return try {
            requireUserId()
            check(trip.tripStatus == TripStatus.SCHEDULED.raw || trip.tripStatus == TripStatus.UNAVAILABLE.raw) {
                "Only a Scheduled or Unavailable trip can be started."
            }
            val batch = db.batch()
            batch.update(
                db.collection("trips").document(trip.id),
                mapOf(
                    "tripStatus" to TripStatus.ACTIVE.raw,
                    "actualDeparture" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("buses").document(trip.busId),
                mapOf(
                    "currentTripId" to trip.id,
                    "status" to if (trip.availableSeats <= 0L) BusStatus.FULL.raw else if (trip.delayMinutes > 0L) BusStatus.DELAYED.raw else BusStatus.ON_TIME.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endTrip(trip: Trip): Result<Unit> {
        val path = "trips/${trip.id}"
        return try {
            requireUserId()
            check(trip.tripStatus == TripStatus.ACTIVE.raw || trip.tripStatus == TripStatus.UNAVAILABLE.raw) {
                "Only an active trip can be completed."
            }
            val batch = db.batch()
            batch.update(
                db.collection("trips").document(trip.id),
                mapOf(
                    "tripStatus" to TripStatus.COMPLETED.raw,
                    "actualArrival" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("buses").document(trip.busId),
                mapOf(
                    "status" to BusStatus.ON_TIME.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAvailableSeats(bus: Bus, trip: Trip?, newAvailableSeats: Long): Result<Unit> {
        val path = "buses/${bus.id}"
        return try {
            requireUserId()
            require(newAvailableSeats in 0L..bus.capacity) {
                "Available seats must be between 0 and ${bus.capacity}."
            }
            val newStatus = when {
                bus.status == BusStatus.UNAVAILABLE.raw -> BusStatus.UNAVAILABLE.raw
                newAvailableSeats == 0L -> BusStatus.FULL.raw
                (trip?.delayMinutes ?: 0L) > 0L -> BusStatus.DELAYED.raw
                else -> BusStatus.ON_TIME.raw
            }
            val batch = db.batch()
            batch.update(
                db.collection("buses").document(bus.id),
                mapOf(
                    "availableSeats" to newAvailableSeats,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (trip != null && trip.tripStatus in listOf(TripStatus.SCHEDULED.raw, TripStatus.ACTIVE.raw)) {
                batch.update(
                    db.collection("trips").document(trip.id),
                    mapOf(
                        "availableSeats" to newAvailableSeats,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishDriverLocation(
        tripId: String,
        busId: String,
        latitude: Double,
        longitude: Double,
        accuracy: Double,
        speedKmh: Double?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val locRef = db.collection("location_updates").document()
        return try {
            requireUserId()
            val locPayload = mutableMapOf<String, Any?>(
                "tripId" to tripId,
                "busId" to busId,
                "driverId" to uid,
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "accuracy" to accuracy.coerceIn(0.0, 5000.0),
                "speedKmh" to speedKmh?.coerceIn(0.0, 200.0),
                "timestamp" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(locRef, locPayload)
            batch.update(
                db.collection("buses").document(busId),
                mapOf(
                    "lastLat" to latitude.coerceIn(-90.0, 90.0),
                    "lastLng" to longitude.coerceIn(-180.0, 180.0),
                    "lastLocationAccuracy" to accuracy.coerceIn(0.0, 5000.0),
                    "lastLocationAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, locRef.path)
            Result.failure(e)
        }
    }

    suspend fun reportDriverProblem(
        trip: Trip,
        category: ProblemCategory,
        description: String,
        estimatedDelayMinutes: Long,
        smartSummary: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val notifRef = db.collection("notifications").document()
        return try {
            requireUserId()
            val cleanDesc = description.trim()
            require(cleanDesc.length in 3..500) { "Description must be 3-500 characters." }

            val isUnavailable = category == ProblemCategory.BREAKDOWN
            val batch = db.batch()
            val messageText = smartSummary?.takeIf { it.isNotBlank() }
                ?: "${trip.busCode} (${trip.routeName}) reported ${category.label}: $cleanDesc"
            val notifPayload = mutableMapOf<String, Any?>(
                "targetGroup" to "route",
                "routeId" to trip.routeId,
                "tripId" to trip.id,
                "busId" to trip.busId,
                "driverId" to uid,
                "notificationType" to category.rawType,
                "title" to "${trip.busCode}: ${category.label}",
                "message" to messageText.take(600),
                "acknowledged" to false,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(notifRef, notifPayload)

            if (trip.tripStatus in listOf(TripStatus.SCHEDULED.raw, TripStatus.ACTIVE.raw)) {
                val tripUpdates = mutableMapOf<String, Any>(
                    "delayMinutes" to estimatedDelayMinutes.coerceIn(0L, 360L),
                    "delayReason" to cleanDesc.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isUnavailable) {
                    tripUpdates["tripStatus"] = TripStatus.UNAVAILABLE.raw
                }
                batch.update(db.collection("trips").document(trip.id), tripUpdates)
            }

            val busStatus = when {
                isUnavailable -> BusStatus.UNAVAILABLE.raw
                estimatedDelayMinutes > 0L -> BusStatus.DELAYED.raw
                else -> BusStatus.ON_TIME.raw
            }
            batch.update(
                db.collection("buses").document(trip.busId),
                mapOf(
                    "status" to busStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, notifRef.path)
            Result.failure(e)
        }
    }

    // --- Admin Management Mutations ---

    suspend fun saveBus(
        existingId: String?,
        busCode: String,
        registrationNumber: String,
        capacity: Long,
        section: BusSection,
        assignedRouteId: String?,
        assignedDriverId: String?,
        assignedDriverName: String?,
        status: BusStatus
    ): Result<Unit> {
        val docRef = if (existingId.isNullOrBlank()) db.collection("buses").document()
        else db.collection("buses").document(existingId)
        return try {
            requireUserId()
            require(busCode.trim().length in 2..30) { "Bus ID must be 2-30 characters" }
            require(registrationNumber.trim().length in 2..30) { "Registration must be 2-30 characters" }
            require(capacity in 1L..120L) { "Capacity must be 1-120 seats" }

            if (existingId.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any?>(
                    "busCode" to busCode.trim(),
                    "registrationNumber" to registrationNumber.trim().uppercase(),
                    "capacity" to capacity,
                    "availableSeats" to capacity,
                    "section" to section.raw,
                    "assignedRouteId" to assignedRouteId?.takeIf { it.isNotBlank() },
                    "assignedDriverId" to assignedDriverId?.takeIf { it.isNotBlank() },
                    "assignedDriverName" to assignedDriverName?.takeIf { it.isNotBlank() },
                    "status" to status.raw,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "busCode" to busCode.trim(),
                    "registrationNumber" to registrationNumber.trim().uppercase(),
                    "capacity" to capacity,
                    "section" to section.raw,
                    "status" to status.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!assignedRouteId.isNullOrBlank()) updates["assignedRouteId"] = assignedRouteId
                if (!assignedDriverId.isNullOrBlank()) updates["assignedDriverId"] = assignedDriverId
                if (!assignedDriverName.isNullOrBlank()) updates["assignedDriverName"] = assignedDriverName
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deactivateBusSafely(bus: Bus, activeTrips: List<Trip>): Result<Unit> {
        return try {
            requireUserId()
            val hasActiveTrip = activeTrips.any {
                it.busId == bus.id && it.tripStatus in listOf(TripStatus.SCHEDULED.raw, TripStatus.ACTIVE.raw)
            }
            if (hasActiveTrip) {
                db.collection("buses").document(bus.id).update(
                    mapOf(
                        "status" to BusStatus.INACTIVE.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.collection("buses").document(bus.id).update(
                    mapOf(
                        "status" to BusStatus.INACTIVE.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "buses/${bus.id}")
            Result.failure(e)
        }
    }

    suspend fun createRoute(
        routeName: String,
        routeCode: String,
        section: BusSection,
        estimatedDurationMinutes: Long,
        distanceKm: Double
    ): Result<String> {
        val docRef = db.collection("routes").document()
        return try {
            requireUserId()
            require(routeName.trim().length in 2..100) { "Route name must be 2-100 characters" }
            require(routeCode.trim().length in 2..20) { "Route code must be 2-20 characters" }
            docRef.set(
                mapOf(
                    "routeName" to routeName.trim(),
                    "routeCode" to routeCode.trim().uppercase(),
                    "section" to section.raw,
                    "active" to true,
                    "orderedStopIds" to emptyList<String>(),
                    "estimatedDurationMinutes" to estimatedDurationMinutes.coerceIn(1L, 300L),
                    "distanceKm" to distanceKm.coerceIn(0.1, 500.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleRouteActive(route: BusRoute): Result<Unit> {
        return try {
            requireUserId()
            db.collection("routes").document(route.id).update(
                mapOf(
                    "active" to !route.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "routes/${route.id}")
            Result.failure(e)
        }
    }

    suspend fun addStopToRoute(
        route: BusRoute,
        stopName: String,
        latitude: Double,
        longitude: Double,
        landmark: String?
    ): Result<Unit> {
        val stopRef = db.collection("stops").document()
        return try {
            requireUserId()
            require(stopName.trim().length in 2..100) { "Stop name must be 2-100 characters" }
            val nextSeq = route.orderedStopIds.size.toLong() + 1L
            val batch = db.batch()
            val stopPayload = mutableMapOf<String, Any?>(
                "stopName" to stopName.trim(),
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "routeId" to route.id,
                "stopSequence" to nextSeq,
                "landmark" to landmark?.trim()?.takeIf { it.isNotBlank() }?.take(120),
                "waitingCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(stopRef, stopPayload)
            batch.update(
                db.collection("routes").document(route.id),
                mapOf(
                    "orderedStopIds" to (route.orderedStopIds + stopRef.id),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, stopRef.path)
            Result.failure(e)
        }
    }

    suspend fun moveStopOrder(route: BusRoute, stops: List<BusStop>, index: Int, moveUp: Boolean): Result<Unit> {
        return try {
            requireUserId()
            val sorted = stops.filter { it.routeId == route.id }.sortedBy { it.stopSequence }.toMutableList()
            val targetIdx = if (moveUp) index - 1 else index + 1
            if (index !in sorted.indices || targetIdx !in sorted.indices) return Result.success(Unit)
            val tmp = sorted[index]
            sorted[index] = sorted[targetIdx]
            sorted[targetIdx] = tmp

            val batch = db.batch()
            sorted.forEachIndexed { i, stop ->
                batch.update(
                    db.collection("stops").document(stop.id),
                    mapOf(
                        "stopSequence" to (i + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("routes").document(route.id),
                mapOf(
                    "orderedStopIds" to sorted.map { it.id },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "routes/${route.id}")
            Result.failure(e)
        }
    }

    suspend fun createRoleGrant(
        email: String,
        role: UserRole,
        fullName: String,
        identifier: String,
        assignedBusId: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanEmail = email.trim().lowercase()
        return try {
            requireUserId()
            require(cleanEmail.contains("@") && cleanEmail.length >= 5) { "Valid Google email required" }
            require(role == UserRole.DRIVER || role == UserRole.ADMIN) { "Grant role must be driver or admin" }
            val payload = mutableMapOf<String, Any?>(
                "email" to cleanEmail,
                "role" to role.raw,
                "fullName" to fullName.trim(),
                "identifier" to identifier.trim().uppercase(),
                "assignedBusId" to assignedBusId?.takeIf { it.isNotBlank() },
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("role_grants").document(cleanEmail).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "role_grants/$cleanEmail")
            Result.failure(e)
        }
    }

    suspend fun updateUserRoleAndStatus(
        user: UniUser,
        newRole: UserRole,
        newStatus: String,
        assignedBusId: String?
    ): Result<Unit> {
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "role" to newRole.raw,
                "accountStatus" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!assignedBusId.isNullOrBlank()) updates["assignedBusId"] = assignedBusId
            db.collection("users").document(user.userId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${user.userId}")
            Result.failure(e)
        }
    }

    suspend fun scheduleTrip(
        bus: Bus,
        driver: UniUser,
        route: BusRoute,
        scheduledDeparture: String,
        tripDate: String,
        existingTrips: List<Trip>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val tripRef = db.collection("trips").document()
        return try {
            requireUserId()
            val cleanTime = scheduledDeparture.trim()
            val cleanDate = tripDate.trim().ifBlank { todayDateStr() }
            require(cleanTime.isNotBlank()) { "Departure time is required." }

            // Conflict validation: no active/scheduled trip for the same bus or driver at the same date & time
            val conflict = existingTrips.firstOrNull { t ->
                t.tripDate == cleanDate &&
                    t.scheduledDeparture.equals(cleanTime, ignoreCase = true) &&
                    t.tripStatus in listOf(TripStatus.SCHEDULED.raw, TripStatus.ACTIVE.raw) &&
                    (t.busId == bus.id || t.driverId == driver.userId)
            }
            if (conflict != null) {
                return Result.failure(
                    IllegalStateException("Schedule conflict: ${conflict.busCode} / ${conflict.driverName} already assigned at $cleanTime on $cleanDate.")
                )
            }

            val batch = db.batch()
            batch.set(
                tripRef,
                mapOf(
                    "busId" to bus.id,
                    "busCode" to bus.busCode,
                    "registrationNumber" to bus.registrationNumber,
                    "driverId" to driver.userId,
                    "driverName" to driver.fullName,
                    "routeId" to route.id,
                    "routeName" to route.routeName,
                    "section" to bus.section,
                    "scheduledDeparture" to cleanTime,
                    "tripDate" to cleanDate,
                    "tripStatus" to TripStatus.SCHEDULED.raw,
                    "delayMinutes" to 0L,
                    "totalSeats" to bus.capacity,
                    "availableSeats" to bus.capacity,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("buses").document(bus.id),
                mapOf(
                    "assignedDriverId" to driver.userId,
                    "assignedDriverName" to driver.fullName,
                    "assignedRouteId" to route.id,
                    "currentTripId" to tripRef.id,
                    "availableSeats" to bus.capacity,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "targetGroup" to "drivers",
                    "recipientId" to driver.userId,
                    "routeId" to route.id,
                    "tripId" to tripRef.id,
                    "busId" to bus.id,
                    "notificationType" to "schedule_change",
                    "title" to "New Trip Assigned: ${bus.busCode}",
                    "message" to "Assigned ${route.routeName} at $cleanTime ($cleanDate).",
                    "acknowledged" to false,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, tripRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelTrip(trip: Trip): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("trips").document(trip.id),
                mapOf(
                    "tripStatus" to TripStatus.CANCELLED.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "targetGroup" to "route",
                    "routeId" to trip.routeId,
                    "tripId" to trip.id,
                    "busId" to trip.busId,
                    "notificationType" to "cancellation",
                    "title" to "Trip Cancelled: ${trip.busCode}",
                    "message" to "The ${trip.scheduledDeparture} trip on ${trip.routeName} has been cancelled by Transport Admin.",
                    "acknowledged" to false,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "trips/${trip.id}")
            Result.failure(e)
        }
    }

    suspend fun publishNotice(
        targetGroup: String,
        notificationType: String,
        title: String,
        message: String,
        routeId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("notifications").document()
        return try {
            requireUserId()
            require(title.trim().length in 2..120) { "Title must be 2-120 characters" }
            require(message.trim().length in 2..600) { "Message must be 2-600 characters" }
            val payload = mutableMapOf<String, Any?>(
                "targetGroup" to targetGroup,
                "routeId" to routeId?.takeIf { it.isNotBlank() },
                "notificationType" to notificationType,
                "title" to title.trim(),
                "message" to message.trim(),
                "acknowledged" to false,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeNotification(notificationId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId).update(
                mapOf("acknowledged" to true)
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun addHelpline(department: String, contactName: String, contactNumber: String): Result<Unit> {
        val ref = db.collection("helplines").document()
        return try {
            requireUserId()
            require(department.trim().length in 2..100) { "Department must be 2-100 chars" }
            require(contactName.trim().length in 2..100) { "Contact name must be 2-100 chars" }
            require(contactNumber.trim().length in 5..30) { "Contact number must be 5-30 chars" }
            ref.set(
                mapOf(
                    "department" to department.trim(),
                    "contactName" to contactName.trim(),
                    "contactNumber" to contactNumber.trim(),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    /**
     * Admin-only one-tap seeder for realistic UAJK Muzaffarabad sample routes, stops, buses,
     * helplines, and daily trips (clearly labeled as sample pilot data).
     */
    suspend fun seedUajkSampleTransportData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            requireUserId()
            val batch = db.batch()
            val today = todayDateStr()

            val routeBoysId = "route_uajk_chehla_kac_boys"
            val routeGirlsId = "route_uajk_city_kac_girls"

            val boysStops = listOf(
                Triple("stop_b1", "Chehla Campus Main Gate", Pair(34.3821, 73.4702)),
                Triple("stop_b2", "CMH Chowk Muzaffarabad", Pair(34.3698, 73.4718)),
                Triple("stop_b3", "Domel Bridge Stop", Pair(34.3552, 73.4675)),
                Triple("stop_b4", "King Abdullah Campus (Chattar Kalas)", Pair(34.3185, 73.4792))
            )
            val girlsStops = listOf(
                Triple("stop_g1", "City Campus (Old Secretariat)", Pair(34.3705, 73.4689)),
                Triple("stop_g2", "Upper Adda / Bank Road", Pair(34.3652, 73.4729)),
                Triple("stop_g3", "Jalalabad Park Stop", Pair(34.3510, 73.4738)),
                Triple("stop_g4", "King Abdullah Campus (Chattar Kalas)", Pair(34.3185, 73.4792))
            )

            batch.set(
                db.collection("routes").document(routeBoysId),
                mapOf(
                    "routeName" to "Chehla Campus - King Abdullah Campus",
                    "routeCode" to "R-01B",
                    "section" to "Boys",
                    "active" to true,
                    "orderedStopIds" to boysStops.map { it.first },
                    "estimatedDurationMinutes" to 35L,
                    "distanceKm" to 14.2,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("routes").document(routeGirlsId),
                mapOf(
                    "routeName" to "City Campus - King Abdullah Campus",
                    "routeCode" to "R-02G",
                    "section" to "Girls",
                    "active" to true,
                    "orderedStopIds" to girlsStops.map { it.first },
                    "estimatedDurationMinutes" to 30L,
                    "distanceKm" to 11.8,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            boysStops.forEachIndexed { idx, (id, name, coords) ->
                batch.set(
                    db.collection("stops").document(id),
                    mapOf(
                        "stopName" to name,
                        "latitude" to coords.first,
                        "longitude" to coords.second,
                        "routeId" to routeBoysId,
                        "stopSequence" to (idx + 1L),
                        "landmark" to "UAJK Boys Shuttle Stop #${idx + 1}",
                        "waitingCount" to if (idx == 1) 4L else 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            girlsStops.forEachIndexed { idx, (id, name, coords) ->
                batch.set(
                    db.collection("stops").document(id),
                    mapOf(
                        "stopName" to name,
                        "latitude" to coords.first,
                        "longitude" to coords.second,
                        "routeId" to routeGirlsId,
                        "stopSequence" to (idx + 1L),
                        "landmark" to "UAJK Girls Shuttle Stop #${idx + 1}",
                        "waitingCount" to if (idx == 0) 3L else 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                db.collection("buses").document("bus_uajk_b01"),
                mapOf(
                    "busCode" to "UAJK-B01",
                    "registrationNumber" to "AJK-4021",
                    "capacity" to 40L,
                    "availableSeats" to 14L,
                    "section" to "Boys",
                    "assignedRouteId" to routeBoysId,
                    "assignedDriverId" to uid,
                    "assignedDriverName" to "Tariq Mehmood",
                    "status" to "on_time",
                    "currentTripId" to "trip_sample_b01",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("buses").document("bus_uajk_g01"),
                mapOf(
                    "busCode" to "UAJK-G01",
                    "registrationNumber" to "AJK-4088",
                    "capacity" to 40L,
                    "availableSeats" to 22L,
                    "section" to "Girls",
                    "assignedRouteId" to routeGirlsId,
                    "assignedDriverId" to uid,
                    "assignedDriverName" to "Rashid Abbasi",
                    "status" to "on_time",
                    "currentTripId" to "trip_sample_g01",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("trips").document("trip_sample_b01"),
                mapOf(
                    "busId" to "bus_uajk_b01",
                    "busCode" to "UAJK-B01",
                    "registrationNumber" to "AJK-4021",
                    "driverId" to uid,
                    "driverName" to "Tariq Mehmood",
                    "routeId" to routeBoysId,
                    "routeName" to "Chehla Campus - King Abdullah Campus",
                    "section" to "Boys",
                    "scheduledDeparture" to "07:45 AM",
                    "tripDate" to today,
                    "tripStatus" to "scheduled",
                    "predictedArrival" to "08:20 AM",
                    "delayMinutes" to 0L,
                    "totalSeats" to 40L,
                    "availableSeats" to 14L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("trips").document("trip_sample_g01"),
                mapOf(
                    "busId" to "bus_uajk_g01",
                    "busCode" to "UAJK-G01",
                    "registrationNumber" to "AJK-4088",
                    "driverId" to uid,
                    "driverName" to "Rashid Abbasi",
                    "routeId" to routeGirlsId,
                    "routeName" to "City Campus - King Abdullah Campus",
                    "section" to "Girls",
                    "scheduledDeparture" to "08:00 AM",
                    "tripDate" to today,
                    "tripStatus" to "scheduled",
                    "predictedArrival" to "08:30 AM",
                    "delayMinutes" to 0L,
                    "totalSeats" to 40L,
                    "availableSeats" to 22L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("helplines").document("helpline_transport_office"),
                mapOf(
                    "department" to "UAJK Transport Office (Chehla Campus)",
                    "contactName" to "Transport Officer",
                    "contactNumber" to "+92-5822-960450",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("helplines").document("helpline_kac_desk"),
                mapOf(
                    "department" to "King Abdullah Campus Transport Desk",
                    "contactName" to "Duty Coordinator",
                    "contactNumber" to "+92-5822-962011",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("notifications").document("notice_uajk_welcome"),
                mapOf(
                    "targetGroup" to "all",
                    "notificationType" to "notice",
                    "title" to "UAJK Shuttle Schedule Active",
                    "message" to "Sample pilot schedule loaded for Chehla, City, and King Abdullah Campuses. Arrive 5 minutes before departure.",
                    "acknowledged" to false,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seed_uajk_data")
            Result.failure(e)
        }
    }
}
