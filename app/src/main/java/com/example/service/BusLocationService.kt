package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.TransitCacheStore
import com.example.data.repository.TransportRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BusLocationService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var repository: TransportRepository
    private lateinit var cacheStore: TransitCacheStore

    private var activeTripId: String? = null
    private var activeBusId: String? = null
    private var activeBusCode: String = ""

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            val tripId = activeTripId ?: return
            val busId = activeBusId ?: return
            if (Firebase.auth.currentUser == null) {
                stopTrackingAndSelf()
                return
            }
            val speedKmh = if (loc.hasSpeed()) (loc.speed * 3.6).coerceIn(0.0, 180.0) else null
            val accuracy = loc.accuracy.toDouble().coerceAtLeast(0.0)
            _trackingState.value = TrackingStatus(
                isTracking = true,
                tripId = tripId,
                busCode = activeBusCode,
                lastLat = loc.latitude,
                lastLng = loc.longitude,
                lastAccuracyMeters = accuracy,
                lastUpdatedMs = System.currentTimeMillis()
            )
            serviceScope.launch {
                cacheStore.saveLastBusLocation(
                    busId = busId,
                    busCode = activeBusCode,
                    lat = loc.latitude,
                    lng = loc.longitude,
                    timestampMillis = System.currentTimeMillis()
                )
                repository.publishDriverLocation(
                    tripId = tripId,
                    busId = busId,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracy = accuracy,
                    speedKmh = speedKmh
                ).onFailure { err ->
                    Log.w(TAG, "Failed to publish GPS update: ${err.message}")
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
        repository = TransportRepository(db)
        cacheStore = TransitCacheStore(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_TRACKING -> {
                stopTrackingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START_TRACKING -> {
                val tripId = intent.getStringExtra(EXTRA_TRIP_ID).orEmpty()
                val busId = intent.getStringExtra(EXTRA_BUS_ID).orEmpty()
                val busCode = intent.getStringExtra(EXTRA_BUS_CODE).orEmpty()
                if (tripId.isBlank() || busId.isBlank()) {
                    stopTrackingAndSelf()
                    return START_NOT_STICKY
                }
                val hasFine = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                val hasCoarse = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasFine && !hasCoarse) {
                    Log.w(TAG, "Location permission missing; cannot start foreground GPS tracking.")
                    stopSelf()
                    return START_NOT_STICKY
                }

                activeTripId = tripId
                activeBusId = busId
                activeBusCode = busCode.ifBlank { busId }

                val notification = buildNotification(activeBusCode)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                startLocationUpdates()
            }
        }
        return START_STICKY
    }

    private fun startLocationUpdates() {
        try {
            fusedClient.removeLocationUpdates(locationCallback)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS)
                .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
                .build()
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            _trackingState.value = _trackingState.value.copy(
                isTracking = true,
                tripId = activeTripId.orEmpty(),
                busCode = activeBusCode
            )
        } catch (se: SecurityException) {
            Log.e(TAG, "SecurityException requesting location updates", se)
            stopTrackingAndSelf()
        }
    }

    private fun stopTrackingAndSelf() {
        try {
            fusedClient.removeLocationUpdates(locationCallback)
        } catch (_: Exception) {
        }
        _trackingState.value = TrackingStatus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "UniRide Bus GPS Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active while sharing university bus location during an authorized trip."
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(busCode: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("UniRide GPS Sharing Active")
            .setContentText("Broadcasting live bus location for $busCode (~10s interval)")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onDestroy() {
        try {
            fusedClient.removeLocationUpdates(locationCallback)
        } catch (_: Exception) {
        }
        _trackingState.value = TrackingStatus()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    data class TrackingStatus(
        val isTracking: Boolean = false,
        val tripId: String = "",
        val busCode: String = "",
        val lastLat: Double? = null,
        val lastLng: Double? = null,
        val lastAccuracyMeters: Double? = null,
        val lastUpdatedMs: Long = 0L
    )

    companion object {
        private const val TAG = "BusLocationService"
        private const val CHANNEL_ID = "uniride_gps_channel"
        private const val NOTIFICATION_ID = 4102
        private const val UPDATE_INTERVAL_MS = 10_000L
        private const val MIN_UPDATE_INTERVAL_MS = 5_000L

        const val ACTION_START_TRACKING = "com.example.action.START_TRACKING"
        const val ACTION_STOP_TRACKING = "com.example.action.STOP_TRACKING"
        const val EXTRA_TRIP_ID = "extra_trip_id"
        const val EXTRA_BUS_ID = "extra_bus_id"
        const val EXTRA_BUS_CODE = "extra_bus_code"

        private val _trackingState = MutableStateFlow(TrackingStatus())
        val trackingState: StateFlow<TrackingStatus> = _trackingState.asStateFlow()

        fun start(context: Context, tripId: String, busId: String, busCode: String) {
            val intent = Intent(context, BusLocationService::class.java).apply {
                action = ACTION_START_TRACKING
                putExtra(EXTRA_TRIP_ID, tripId)
                putExtra(EXTRA_BUS_ID, busId)
                putExtra(EXTRA_BUS_CODE, busCode)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BusLocationService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            context.startService(intent)
        }
    }
}
