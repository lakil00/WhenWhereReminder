package com.example.whenwherereminder.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.whenwherereminder.R
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@SuppressLint("MissingPermission")
@Composable
internal fun LocationMapPicker(
    initialLatitude: Double?,
    initialLongitude: Double?,
    initialRadius: String,
    canCenterOnCurrentLocation: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (LatLng, Int) -> Unit,
) {
    val hasInitialPoint = initialLatitude != null && initialLatitude in -90.0..90.0 &&
        initialLongitude != null && initialLongitude in -180.0..180.0
    var latitude by rememberSaveable { mutableStateOf(initialLatitude.takeIf { hasInitialPoint }) }
    var longitude by rememberSaveable { mutableStateOf(initialLongitude.takeIf { hasInitialPoint }) }
    var radius by rememberSaveable {
        mutableStateOf(initialRadius.trim().toIntOrNull()?.takeIf { it > 0 }?.toString() ?: "250")
    }
    val point = latitude?.let { lat -> longitude?.let { lng -> LatLng(lat, lng) } }
    val meters = radius.trim().toIntOrNull()?.takeIf { it > 0 }
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(point ?: LatLng(0.0, 0.0), if (point == null) 2f else 16f)
    }
    val context = LocalContext.current
    var skipAutoCenter by rememberSaveable { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(loaded) {
        if (!loaded) {
            delay(12_000)
            slow = true
        }
    }
    LaunchedEffect(loaded, canCenterOnCurrentLocation, skipAutoCenter) {
        if (!loaded || !canCenterOnCurrentLocation || hasInitialPoint || skipAutoCenter) return@LaunchedEffect
        val initialCamera = camera.position
        val cancellation = CancellationTokenSource()
        try {
            val request = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(30_000)
                .setDurationMillis(8_000)
                .build()
            val fix = LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(request, cancellation.token).await(cancellation)
            if (fix != null && !skipAutoCenter && !camera.isMoving && camera.position == initialCamera) {
                camera.move(CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude, fix.longitude), 16f))
            }
        } catch (_: SecurityException) {
            // Foreground location access may have been revoked after the permission check.
        } catch (_: com.google.android.gms.common.api.ApiException) {
            // Map selection remains available when Play services cannot return a fix.
        } finally {
            cancellation.cancel()
        }
        skipAutoCenter = true
    }
    val outline = MaterialTheme.colorScheme.primary

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize().imePadding()) {
            Column {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.pick_on_map), style = MaterialTheme.typography.titleLarge)
                    val hint = when {
                        loaded -> R.string.map_tap_hint
                        slow -> R.string.map_slow
                        else -> R.string.map_loading
                    }
                    Text(stringResource(hint))
                    OutlinedButton(onClick = {
                        skipAutoCenter = true
                        showSearch = true
                    }, enabled = loaded) {
                        Text(stringResource(R.string.place_search_open))
                    }
                }
                GoogleMap(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("location_map"),
                    cameraPositionState = camera,
                    onMapLoaded = { loaded = true },
                    onMapClick = {
                        skipAutoCenter = true
                        latitude = it.latitude
                        longitude = it.longitude
                    },
                ) {
                    if (point != null) {
                        Marker(state = rememberUpdatedMarkerState(point))
                        if (meters != null) {
                            Circle(center = point, radius = meters.toDouble(), strokeColor = outline,
                                fillColor = outline.copy(alpha = 0.2f))
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    RadiusField(radius = radius, onChange = { radius = it }, enabled = true)
                    if (meters == null) {
                        Text(stringResource(R.string.invalid_radius), color = MaterialTheme.colorScheme.error)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                        Button(
                            onClick = { if (point != null && meters != null) onConfirm(point, meters) },
                            enabled = loaded && point != null && meters != null,
                        ) { Text(stringResource(R.string.use_map_location)) }
                    }
                }
            }
        }
    }
    if (showSearch) {
        PlaceSearchDialog(
            onDismiss = { showSearch = false },
            onSelect = { selected ->
                latitude = selected.latitude
                longitude = selected.longitude
                camera.move(CameraUpdateFactory.newLatLngZoom(selected, 16f))
                showSearch = false
            },
        )
    }
}
