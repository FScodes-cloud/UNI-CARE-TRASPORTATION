package com.example.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@JsonClass(generateAdapter = true)
data class OsrmRouteResponse(
    val code: String = "",
    val routes: List<OsrmRoute> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OsrmRoute(
    val distance: Double = 0.0, // meters
    val duration: Double = 0.0  // seconds
)

interface OsrmApi {
    @GET("route/v1/driving/{coordinates}")
    suspend fun getRoute(
        @Path("coordinates", encoded = true) coordinates: String,
        @Query("overview") overview: String = "false"
    ): OsrmRouteResponse
}

data class EtaEstimate(
    val distanceKm: Double,
    val estimatedMinutes: Int,
    val sourceLabel: String,
    val predictedDelayMinutes: Int
)

object RoutingAndDelayPredictor {
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val api: OsrmApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://router.project-osrm.org/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OsrmApi::class.java)
    }

    /**
     * Computes road distance & ETA via OSRM with automatic Haversine + baseline ML speed fallback.
     * Note: Distance-and-speed baseline is used until sufficient real university pilot trip records
     * are collected and evaluated with the Python Scikit-learn regression pipeline.
     */
    suspend fun estimateEta(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double,
        reportedDelayMinutes: Int = 0,
        hourOfDay: Int = 8
    ): EtaEstimate = withContext(Dispatchers.IO) {
        val peakCongestionFactor = when (hourOfDay) {
            in 7..9, in 13..15 -> 1.18 // Muzaffarabad morning & afternoon university peak
            else -> 1.0
        }

        val osrmResult = runCatching {
            val coords = "$fromLng,$fromLat;$toLng,$toLat"
            val resp = api.getRoute(coords)
            resp.routes.firstOrNull()
        }.getOrNull()

        if (osrmResult != null && osrmResult.distance > 0.0) {
            val km = osrmResult.distance / 1000.0
            val baseMins = (osrmResult.duration / 60.0) * peakCongestionFactor
            val totalMins = (baseMins + reportedDelayMinutes).roundToInt().coerceAtLeast(1)
            EtaEstimate(
                distanceKm = (km * 10.0).roundToInt() / 10.0,
                estimatedMinutes = totalMins,
                sourceLabel = "OSRM Road Route + Baseline Predictor",
                predictedDelayMinutes = reportedDelayMinutes
            )
        } else {
            val straightKm = haversineKm(fromLat, fromLng, toLat, toLng)
            val roadKm = straightKm * 1.35 // Kashmir mountain terrain road winding factor
            val avgSpeedKmh = 28.0 // Muzaffarabad city-to-campus average shuttle speed
            val baseMins = ((roadKm / avgSpeedKmh) * 60.0) * peakCongestionFactor
            val totalMins = (baseMins + reportedDelayMinutes).roundToInt().coerceAtLeast(1)
            EtaEstimate(
                distanceKm = (roadKm * 10.0).roundToInt() / 10.0,
                estimatedMinutes = totalMins,
                sourceLabel = "Distance-Speed Baseline (Offline/Fallback)",
                predictedDelayMinutes = reportedDelayMinutes
            )
        }
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
