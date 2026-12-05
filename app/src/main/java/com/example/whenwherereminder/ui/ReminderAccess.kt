package com.example.whenwherereminder.ui

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.whenwherereminder.R
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

internal data class ReminderAccess(
    val precise: Boolean,
    val background: Boolean,
    val notificationsEnabled: Boolean,
    val locationEnabled: Boolean,
    val playServicesAvailable: Boolean,
    val backgroundRestricted: Boolean,
    val requestPrecise: () -> Unit,
    val requestBackground: () -> Unit,
    val requestNotifications: () -> Unit,
    val openLocationSettings: () -> Unit,
    val openAppSettings: () -> Unit,
    val refresh: () -> Unit,
    val prompt: PermissionPrompt?,
) {
    val ready: Boolean
        get() = precise && background && notificationsEnabled && locationEnabled &&
            playServicesAvailable && !backgroundRestricted
}

internal data class PermissionPrompt(
    @param:StringRes val title: Int,
    @param:StringRes val message: Int,
    @param:StringRes val actionLabel: Int,
    val backgroundOptionLabel: String?,
    val confirm: () -> Unit,
    val dismiss: () -> Unit,
)

private enum class AccessRequest(val permission: String, val title: Int, val explanation: Int) {
    Precise(Manifest.permission.ACCESS_FINE_LOCATION, R.string.precise_location, R.string.precise_explanation),
    Background(
        Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        R.string.background_location,
        R.string.background_explanation,
    ),
    Notifications(
        Manifest.permission.POST_NOTIFICATIONS,
        R.string.notifications,
        R.string.notifications_explanation,
    ),
}

@Composable
internal fun rememberReminderAccess(
    activity: ComponentActivity,
    refreshCount: Int,
    refresh: () -> Unit,
): ReminderAccess {
    var pending by rememberSaveable { mutableStateOf<AccessRequest?>(null) }
    val requests = activity.getSharedPreferences("permission_requests", Context.MODE_PRIVATE)
    val foregroundRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { refresh() }
    val singleRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { refresh() }

    // The observed refresh count invalidates the permission snapshot after a result or app resume.
    val state = key(refreshCount) { readAccess(activity) }
    return run {
        fun openAppSettings() {
            activity.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)),
            )
        }

        val prompt = pending?.let { request ->
            val showSettings = when {
                request == AccessRequest.Background && Build.VERSION.SDK_INT >= 30 -> true
                request == AccessRequest.Notifications && Build.VERSION.SDK_INT < 33 -> true
                request == AccessRequest.Notifications && activity.hasPermission(request.permission) -> true
                else -> requests.getBoolean(request.name, false) &&
                    !activity.shouldShowRequestPermissionRationale(request.permission)
            }
            PermissionPrompt(
                title = request.title,
                message = request.explanation,
                actionLabel = if (showSettings) R.string.open_settings else R.string.continue_label,
                backgroundOptionLabel = if (request == AccessRequest.Background && Build.VERSION.SDK_INT >= 30) {
                    activity.packageManager.backgroundPermissionOptionLabel.toString()
                } else {
                    null
                },
                dismiss = { pending = null },
                confirm = {
                    pending = null
                    if (showSettings) {
                        if (request == AccessRequest.Notifications && Build.VERSION.SDK_INT >= 26) {
                            activity.openNotificationSettings()
                        } else {
                            openAppSettings()
                        }
                    } else if (request != AccessRequest.Background || activity.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
                        requests.edit().putBoolean(request.name, true).apply()
                        if (request == AccessRequest.Precise) {
                            foregroundRequest.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                            )
                        } else {
                            singleRequest.launch(request.permission)
                        }
                    }
                },
            )
        }

        ReminderAccess(
            precise = state.precise,
            background = state.background,
            notificationsEnabled = state.notificationsEnabled,
            locationEnabled = state.locationEnabled,
            playServicesAvailable = state.playServicesAvailable,
            backgroundRestricted = state.backgroundRestricted,
            requestPrecise = { pending = AccessRequest.Precise },
            requestBackground = { if (state.precise) pending = AccessRequest.Background },
            requestNotifications = { pending = AccessRequest.Notifications },
            openLocationSettings = { activity.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
            openAppSettings = ::openAppSettings,
            refresh = refresh,
            prompt = prompt,
        )
    }
}

private data class AccessState(
    val precise: Boolean,
    val background: Boolean,
    val notificationsEnabled: Boolean,
    val locationEnabled: Boolean,
    val playServicesAvailable: Boolean,
    val backgroundRestricted: Boolean,
)

private fun readAccess(activity: ComponentActivity): AccessState {
    val precise = activity.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
    val channelBlocked = Build.VERSION.SDK_INT >= 26 &&
        activity.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(REMINDER_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
    return AccessState(
        precise = precise,
        background = if (Build.VERSION.SDK_INT >= 29) {
            activity.hasPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            precise
        },
        notificationsEnabled = NotificationManagerCompat.from(activity).areNotificationsEnabled() &&
            !channelBlocked,
        locationEnabled = activity.getSystemService(LocationManager::class.java)?.let {
            LocationManagerCompat.isLocationEnabled(it)
        } == true,
        playServicesAvailable = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(activity) ==
            ConnectionResult.SUCCESS,
        backgroundRestricted = Build.VERSION.SDK_INT >= 28 &&
            activity.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted == true,
    )
}

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@androidx.annotation.RequiresApi(26)
private fun ComponentActivity.openNotificationSettings() {
    val channelBlocked = getSystemService(NotificationManager::class.java)
        ?.getNotificationChannel(REMINDER_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
    val action = if (channelBlocked && NotificationManagerCompat.from(this).areNotificationsEnabled()) {
        Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
    } else {
        Settings.ACTION_APP_NOTIFICATION_SETTINGS
    }
    startActivity(Intent(action).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        if (action == Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS) {
            putExtra(Settings.EXTRA_CHANNEL_ID, REMINDER_CHANNEL)
        }
    })
}

private const val REMINDER_CHANNEL = "reminders"

@Composable
internal fun PermissionRationaleDialog(prompt: PermissionPrompt) {
    AlertDialog(
        onDismissRequest = prompt.dismiss,
        title = { Text(stringResource(prompt.title)) },
        text = {
            val message = prompt.backgroundOptionLabel?.let {
                stringResource(R.string.background_explanation_settings, it)
            } ?: stringResource(prompt.message)
            Text(message)
        },
        confirmButton = {
            TextButton(onClick = prompt.confirm) { Text(stringResource(prompt.actionLabel)) }
        },
        dismissButton = {
            TextButton(onClick = prompt.dismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
internal fun ReminderSetupDialog(
    access: ReminderAccess,
    geofenceLimitExceeded: Boolean,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder_setup)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (access.ready) {
                    Text(stringResource(R.string.setup_ready))
                }
                if (!access.playServicesAvailable) {
                    Text(stringResource(R.string.play_services_unavailable))
                }
                if (access.backgroundRestricted) {
                    Text(stringResource(R.string.background_restricted))
                    TextButton(onClick = access.openAppSettings) { Text(stringResource(R.string.open_settings)) }
                }
                if (!access.locationEnabled) {
                    Text(stringResource(R.string.location_services_needed))
                    TextButton(onClick = access.openLocationSettings) { Text(stringResource(R.string.open_settings)) }
                }
                if (!access.precise) {
                    TextButton(onClick = access.requestPrecise) { Text(stringResource(R.string.grant_precise_location)) }
                } else if (!access.background) {
                    TextButton(onClick = access.requestBackground) {
                        Text(stringResource(R.string.grant_background_location))
                    }
                }
                if (!access.notificationsEnabled) {
                    TextButton(onClick = access.requestNotifications) {
                        Text(stringResource(R.string.enable_notifications))
                    }
                }
                if (geofenceLimitExceeded) {
                    Text(stringResource(R.string.geofence_limit))
                }
                Text(stringResource(R.string.delivery_may_be_delayed))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}
