package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uniRideDataStore: DataStore<Preferences> by preferencesDataStore(name = "uniride_cache")

data class CachedBusLocation(
    val busId: String = "",
    val busCode: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val timestampMillis: Long = 0L
)

class TransitCacheStore(private val context: Context) {
    private val keyBusId = stringPreferencesKey("cached_bus_id")
    private val keyBusCode = stringPreferencesKey("cached_bus_code")
    private val keyLat = doublePreferencesKey("cached_bus_lat")
    private val keyLng = doublePreferencesKey("cached_bus_lng")
    private val keyTs = longPreferencesKey("cached_bus_ts")
    private val keySection = stringPreferencesKey("preferred_section")

    val cachedLocation: Flow<CachedBusLocation?> = context.uniRideDataStore.data.map { prefs ->
        val busId = prefs[keyBusId] ?: return@map null
        val lat = prefs[keyLat] ?: return@map null
        val lng = prefs[keyLng] ?: return@map null
        CachedBusLocation(
            busId = busId,
            busCode = prefs[keyBusCode].orEmpty(),
            lat = lat,
            lng = lng,
            timestampMillis = prefs[keyTs] ?: 0L
        )
    }

    val preferredSection: Flow<String> = context.uniRideDataStore.data.map { prefs ->
        prefs[keySection] ?: "Boys"
    }

    suspend fun saveLastBusLocation(
        busId: String,
        busCode: String,
        lat: Double,
        lng: Double,
        timestampMillis: Long
    ) {
        context.uniRideDataStore.edit { prefs ->
            prefs[keyBusId] = busId
            prefs[keyBusCode] = busCode
            prefs[keyLat] = lat
            prefs[keyLng] = lng
            prefs[keyTs] = timestampMillis
        }
    }

    suspend fun savePreferredSection(section: String) {
        context.uniRideDataStore.edit { prefs ->
            prefs[keySection] = section
        }
    }
}
