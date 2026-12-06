package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.data.model.Bus
import com.example.data.model.BusStop
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File

data class MapBusPin(
    val bus: Bus,
    val lat: Double,
    val lng: Double,
    val isSimulated: Boolean,
    val lastUpdatedMs: Long
)

@Composable
fun OsmBusMapView(
    stops: List<BusStop>,
    busPins: List<MapBusPin>,
    selectedPickupStopId: String? = null,
    isDemoMode: Boolean = false,
    isStaleWarning: Boolean = false,
    isOfflineCacheNotice: Boolean = false,
    onBusPinSelected: ((Bus) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidBasePath = context.cacheDir
            osmdroidTileCache = File(context.cacheDir, "osmdroid")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(13.2)
            // Center on Muzaffarabad / UAJK corridor by default
            controller.setCenter(GeoPoint(34.3550, 73.4730))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .testTag("osm_bus_map")
    ) {
        AndroidView(
            factory = { mapView },
            update = { view ->
                view.overlays.clear()

                val sortedStops = stops.sortedBy { it.stopSequence }
                if (sortedStops.size >= 2) {
                    val polyline = Polyline(view).apply {
                        setPoints(sortedStops.map { GeoPoint(it.latitude, it.longitude) })
                        outlinePaint.color = AndroidColor.parseColor("#0B6E5C")
                        outlinePaint.strokeWidth = 9f
                    }
                    view.overlays.add(polyline)
                }

                sortedStops.forEach { stop ->
                    val isPickup = stop.id == selectedPickupStopId
                    val marker = Marker(view).apply {
                        position = GeoPoint(stop.latitude, stop.longitude)
                        title = "${stop.stopSequence}. ${stop.stopName}"
                        snippet = if (isPickup) "Your Pickup Stop • Waiting: ${stop.waitingCount}" else "Waiting: ${stop.waitingCount}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setSize(if (isPickup) 38 else 26, if (isPickup) 38 else 26)
                            setColor(
                                if (isPickup) AndroidColor.parseColor("#D97706")
                                else AndroidColor.parseColor("#FFFFFF")
                            )
                            setStroke(
                                5,
                                if (isPickup) AndroidColor.parseColor("#FFFFFF")
                                else AndroidColor.parseColor("#0B6E5C")
                            )
                        }
                    }
                    view.overlays.add(marker)
                }

                busPins.forEach { pin ->
                    val marker = Marker(view).apply {
                        position = GeoPoint(pin.lat, pin.lng)
                        title = "${pin.bus.busCode} (${pin.bus.registrationNumber})"
                        snippet = "${if (pin.isSimulated) "[DEMO] " else ""}Seats: ${pin.bus.availableSeats}/${pin.bus.capacity} • ${formatMillisAge(pin.lastUpdatedMs)}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setSize(46, 46)
                            setColor(
                                if (pin.isSimulated) AndroidColor.parseColor("#D97706")
                                else AndroidColor.parseColor("#059669")
                            )
                            setStroke(6, AndroidColor.WHITE)
                        }
                        setOnMarkerClickListener { m, _ ->
                            m.showInfoWindow()
                            onBusPinSelected?.invoke(pin.bus)
                            true
                        }
                    }
                    view.overlays.add(marker)
                }

                val targetPoint = busPins.firstOrNull()?.let { GeoPoint(it.lat, it.lng) }
                    ?: sortedStops.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
                if (targetPoint != null && busPins.size == 1) {
                    view.controller.animateTo(targetPoint)
                }
                view.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top status badges
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isDemoMode) {
                Surface(
                    color = StatusWarning.copy(alpha = 0.94f),
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("DEMONSTRATION MODE (Simulated GPS)", style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else if (busPins.isNotEmpty()) {
                Surface(
                    color = (if (isStaleWarning) StatusWarning else StatusSuccess).copy(alpha = 0.92f),
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isStaleWarning) "Stale GPS (>60s)" else "Live OSM Telemetry",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (isOfflineCacheNotice) {
                Surface(
                    color = StatusError.copy(alpha = 0.92f),
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Showing cached last known position", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Recenter FAB button
        FilledTonalIconButton(
            onClick = {
                val target = busPins.firstOrNull()?.let { GeoPoint(it.lat, it.lng) }
                    ?: stops.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
                    ?: GeoPoint(34.3550, 73.4730)
                mapView.controller.animateTo(target)
                mapView.controller.setZoom(13.8)
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .testTag("map_recenter_button")
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = "Recenter map")
        }
    }
}
