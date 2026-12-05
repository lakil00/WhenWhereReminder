package com.example.whenwherereminder.trigger

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.whenwherereminder.notification.ReminderNotifications
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal object MonitoringControl {
    enum class State { Stopped, Starting, Waiting, Locating, NeedsResume }

    private val mutableState = MutableStateFlow(State.Stopped)
    val state = mutableState.asStateFlow()
    val refresh = MutableStateFlow(0)

    fun isRunning(): Boolean =
        state.value in setOf(State.Starting, State.Waiting, State.Locating)

    fun canMonitor(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED &&
            context.getSystemService(LocationManager::class.java)?.let(LocationManagerCompat::isLocationEnabled) == true &&
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 26 || enabledChannels(context))

    @androidx.annotation.RequiresApi(26)
    private fun enabledChannels(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return listOf(MonitoringNotifications.CHANNEL, ReminderNotifications.CHANNEL).none {
            manager.getNotificationChannel(it)?.importance == NotificationManager.IMPORTANCE_NONE
        }
    }

    fun requested(context: Context): Boolean =
        context.getSharedPreferences("monitoring", Context.MODE_PRIVATE).getBoolean("requested", false)

    fun publish(value: State) {
        mutableState.value = value
    }

    fun requestRefresh() = refresh.update { it + 1 }

    fun restoreDisplay(context: Context) {
        if (!isRunning()) publish(if (requested(context)) State.NeedsResume else State.Stopped)
    }

    fun start(activity: ComponentActivity): Boolean {
        if (!canMonitor(activity)) return false
        setRequested(activity, true)
        publish(State.Starting)
        return try {
            ContextCompat.startForegroundService(activity, Intent(activity, LocationMonitoringService::class.java))
            true
        } catch (_: IllegalStateException) {
            publish(State.NeedsResume)
            false
        } catch (_: SecurityException) {
            publish(State.NeedsResume)
            false
        }
    }

    fun stop(context: Context) {
        setRequested(context, false)
        publish(State.Stopped)
        context.stopService(Intent(context, LocationMonitoringService::class.java))
        MonitoringNotifications(context).cancelResume()
    }

    private fun setRequested(context: Context, value: Boolean) {
        context.getSharedPreferences("monitoring", Context.MODE_PRIVATE)
            .edit().putBoolean("requested", value).apply()
    }
}
