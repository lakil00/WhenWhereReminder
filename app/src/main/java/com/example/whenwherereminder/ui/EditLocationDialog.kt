package com.example.whenwherereminder.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.whenwherereminder.BuildConfig
import com.example.whenwherereminder.R
import com.example.whenwherereminder.domain.model.SavedLocation
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

@Composable
internal fun EditLocationDialog(
    activity: ComponentActivity,
    existing: SavedLocation?,
    busy: Boolean,
    access: ReminderAccess,
    onSave: (SavedLocation) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var latitude by rememberSaveable { mutableStateOf(existing?.latitude?.toString().orEmpty()) }
    var longitude by rememberSaveable { mutableStateOf(existing?.longitude?.toString().orEmpty()) }
    var radius by rememberSaveable { mutableStateOf((existing?.radiusMeters ?: 250).toString()) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingFix by rememberSaveable { mutableStateOf(false) }
    var pickingOnMap by rememberSaveable { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }

    DisposableEffect(activity, pendingFix, access.precise, access.locationEnabled) {
        val attempt = CancellationTokenSource()
        var active = true
        if (pendingFix && access.precise && access.locationEnabled) {
            locating = true
            error = null
            val request = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(0)
                .setDurationMillis(15_000)
                .build()
            try {
                LocationServices.getFusedLocationProviderClient(activity)
                    .getCurrentLocation(request, attempt.token)
                    .addOnCompleteListener { task ->
                        if (active) {
                            val fix = if (task.isSuccessful) task.result else null
                            if (fix == null) {
                                error = R.string.current_location_unavailable
                            } else {
                                latitude = fix.latitude.toString()
                                longitude = fix.longitude.toString()
                            }
                            pendingFix = false
                            locating = false
                        }
                    }
            } catch (_: SecurityException) {
                access.refresh()
                pendingFix = false
                locating = false
                error = R.string.current_location_unavailable
            }
        } else if (locating) {
            locating = false
            pendingFix = false
            error = R.string.current_location_unavailable
        }
        onDispose {
            active = false
            attempt.cancel()
        }
    }

    if (pickingOnMap) {
        LocationMapPicker(
            initialLatitude = latitude.trim().toDoubleOrNull(),
            initialLongitude = longitude.trim().toDoubleOrNull(),
            initialRadius = radius,
            canCenterOnCurrentLocation = existing == null && access.precise && access.locationEnabled,
            onDismiss = { pickingOnMap = false },
            onConfirm = { point, meters ->
                latitude = point.latitude.toString()
                longitude = point.longitude.toString()
                radius = meters.toString()
                error = null
                pickingOnMap = false
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(if (existing == null) R.string.add_location else R.string.edit_location)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.location_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = {
                        if (!access.locationEnabled) {
                            error = R.string.location_services_needed
                        } else if (!access.playServicesAvailable) {
                            error = R.string.play_services_unavailable
                        } else {
                            pendingFix = true
                            if (!access.precise) access.requestPrecise()
                        }
                    },
                    enabled = !busy && !locating,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(if (locating) R.string.locating else R.string.use_current_location))
                }
                OutlinedButton(
                    onClick = {
                        when {
                            !BuildConfig.MAPS_CONFIGURED -> error = R.string.map_not_configured
                            !access.playServicesAvailable -> error = R.string.play_services_unavailable
                            else -> pickingOnMap = true
                        }
                    },
                    enabled = !busy && !locating,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.pick_on_map))
                }
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    label = { Text(stringResource(R.string.latitude)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy && !locating,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    label = { Text(stringResource(R.string.longitude)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy && !locating,
                    singleLine = true,
                )
                RadiusField(radius = radius, onChange = { radius = it }, enabled = !busy)
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val lat = latitude.trim().toDoubleOrNull()
                    val lng = longitude.trim().toDoubleOrNull()
                    val meters = radius.trim().toIntOrNull()
                    error = when {
                        name.isBlank() -> R.string.enter_location_name
                        lat == null || lat !in -90.0..90.0 -> R.string.invalid_latitude
                        lng == null || lng !in -180.0..180.0 -> R.string.invalid_longitude
                        meters == null || meters <= 0 -> R.string.invalid_radius
                        else -> null
                    }
                    if (error == null && lat != null && lng != null && meters != null) {
                        onSave(SavedLocation(existing?.id ?: 0, name.trim(), lat, lng, meters))
                    }
                },
                enabled = !busy && !locating,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.cancel)) }
        },
    )
}
