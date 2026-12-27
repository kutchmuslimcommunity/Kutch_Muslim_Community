package com.kutchmuslim.enterprise.features.safety

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.KmcMuted

internal data class FamilyMapMarker(
    val id: String, val label: String, val point: SafetyLocationRepository.Position
)

/** Google street map, markers, route and geofence circles. No Firebase operations here. */
@Composable
internal fun SafetyFamilyMapUi(
    gu: Boolean,
    markers: List<FamilyMapMarker>,
    route: List<SafetyLocationRepository.Position> = emptyList(),
    places: List<SafetyLocationRepository.Place> = emptyList(),
    onPick: ((SafetyLocationRepository.Position) -> Unit)? = null,
    onMarkerTap: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val configured = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= 33)
                context.packageManager.getApplicationInfo(context.packageName,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
            else context.packageManager.getApplicationInfo(
                context.packageName, PackageManager.GET_META_DATA)
            !info.metaData?.getString("com.google.android.geo.API_KEY").isNullOrBlank()
        }.getOrDefault(false)
    }
    val points = markers.map { LatLng(it.point.latitude, it.point.longitude) } +
        route.map { LatLng(it.latitude, it.longitude) }
    val first = points.firstOrNull() ?: LatLng(20.5937, 78.9629)
    val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(first, 12f) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(points, loaded) {
        if (loaded && points.isNotEmpty()) {
            if (points.size == 1) camera.animate(CameraUpdateFactory.newLatLngZoom(points.first(), 15f))
            else {
                val bounds = LatLngBounds.builder().apply { points.forEach { include(it) } }.build()
                camera.animate(CameraUpdateFactory.newLatLngBounds(bounds, 64))
            }
        }
    }
    if (!configured) {
        Text(bilingual(gu,
            "Google Maps requires a restricted KMC Maps API key. Set KMC_MAPS_API_KEY in your private Gradle properties.",
            "Google Maps માટે સુરક્ષિત KMC Maps API કી જરૂરી છે. ખાનગી Gradle ગોઠવણીમાં KMC_MAPS_API_KEY સેટ કરો."),
            color = KmcMuted, modifier = modifier.padding(12.dp))
    } else {
        GoogleMap(
            modifier = modifier,
            cameraPositionState = camera,
            properties = MapProperties(isMyLocationEnabled = false),
            uiSettings = MapUiSettings(myLocationButtonEnabled = false, zoomControlsEnabled = true),
            onMapLoaded = { loaded = true },
            onMapClick = { coordinate -> onPick?.invoke(
                SafetyLocationRepository.Position(coordinate.latitude, coordinate.longitude,
                    0.0, System.currentTimeMillis())) }
        ) {
            markers.forEach { marker ->
                Marker(state = MarkerState(position = LatLng(
                    marker.point.latitude, marker.point.longitude)), title = marker.label,
                    onClick = { onMarkerTap(marker.id); false })
            }
            if (route.size >= 2) Polyline(
                points = route.map { LatLng(it.latitude, it.longitude) }, width = 7f)
            places.forEach { place ->
                Circle(center = LatLng(place.latitude, place.longitude),
                    radius = place.radiusMeters.toDouble(), strokeWidth = 3f)
            }
        }
    }
}
