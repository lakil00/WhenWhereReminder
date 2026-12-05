package com.example.whenwherereminder.trigger

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.engine.LocationEvidence
import com.example.whenwherereminder.domain.engine.RuleEngine
import com.example.whenwherereminder.domain.engine.TimeWindow
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.notification.ReminderNotifications
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.time.ZoneId

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val repository = RoomReminderRepository.create(context)
    private val notifications = ReminderNotifications(context)

    override suspend fun doWork(): Result = mutex.withLock {
        val reminders = repository.currentReminders()
        notifications.removeObsolete(reminders)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val pending = reminders.mapNotNull { reminder ->
            val window = TimeWindow.resolve(reminder.date, reminder.startTime, reminder.endTime, zone)
            if (window == null || window.endMillis <= now ||
                !reminder.enabled || reminder.completed || reminder.notified
            ) null else ScheduledReminder(reminder, window)
        }.sortedBy { it.window.startMillis }

        scheduleWindowCheck(pending.firstOrNull { it.window.startMillis > now }?.window?.startMillis)

        val entryFix = ReminderRuntime.takeEntryFix()
        if (hasPermission(ACCESS_FINE_LOCATION) &&
            notifications.canPost() && pending.any { it.window.startMillis <= now }
        ) {
            val fix = entryFix ?: currentLocation()
            if (fix != null) {
                updateNotifications(pending, fix)
            } else if (!inputData.getBoolean(ReminderRuntime.LOCATION_RETRY, false) &&
                pending.any { it.window.startMillis <= now && it.window.endMillis - now > 45_000 }
            ) {
                ReminderRuntime(applicationContext).retryLocation()
            }
        }
        updateGeofences(pending, inputData.getBoolean(ReminderRuntime.REPAIR, true))
        Result.success()
    }

    private suspend fun updateNotifications(pending: List<ScheduledReminder>, fix: Location) {
        val observedAgeMillis = (SystemClock.elapsedRealtimeNanos() - fix.elapsedRealtimeNanos) / 1_000_000
        if (observedAgeMillis < 0 || observedAgeMillis > 120_000) return
        val observedAt = System.currentTimeMillis() - observedAgeMillis
        val distance = FloatArray(1)
        for ((reminder, window) in pending) {
            Location.distanceBetween(fix.latitude, fix.longitude, reminder.latitude, reminder.longitude, distance)
            val eligible = RuleEngine.evaluate(
                window, System.currentTimeMillis(), reminder.enabled, reminder.notified,
                reminder.completed, reminder.radiusMeters, LocationEvidence(observedAt, distance[0].toDouble())
            )
            if (!eligible || !notifications.canPost() ||
                !repository.claimNotification(reminder.id, reminder.revision)
            ) continue
            val claimed = repository.getReminder(reminder.id)
            if (claimed?.revision != reminder.revision || !claimed.enabled || claimed.completed || !claimed.notified) {
                continue
            }
            if (!notifications.post(reminder)) repository.releaseNotification(reminder.id, reminder.revision)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        if (!hasPermission(ACCESS_FINE_LOCATION)) return null
        val token = CancellationTokenSource()
        return try {
            val request = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(30_000)
                .setDurationMillis(8_000)
                .build()
            LocationServices.getFusedLocationProviderClient(applicationContext)
                .getCurrentLocation(request, token.token).await()
        } catch (_: SecurityException) {
            null
        } catch (_: ApiException) {
            null
        } finally {
            token.cancel()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun updateGeofences(pending: List<ScheduledReminder>, repair: Boolean) {
        val context = applicationContext
        val prefs = context.getSharedPreferences("geofence_registration", Context.MODE_PRIVATE)
        val previous = prefs.getStringSet("request_ids", emptySet()).orEmpty()
        val client = LocationServices.getGeofencingClient(context)
        val callback = PendingIntent.getBroadcast(
            context, 0, Intent(context, TriggerReceiver::class.java).setAction(ReminderRuntime.GEOFENCE),
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        )
        val hasLocationAccess = hasPermission(ACCESS_FINE_LOCATION) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || hasPermission(ACCESS_BACKGROUND_LOCATION))
        if (!hasLocationAccess) {
            callback.cancel()
            prefs.edit().remove("request_ids").apply()
            return
        }

        val now = System.currentTimeMillis()
        val available = pending.filter { it.window.endMillis > now }.take(100)
        val current = available.map { it.requestId }.toSet()
        val added = if (repair) available else available.filter { it.requestId !in previous }
        try {
            val obsolete = previous - current
            if (obsolete.isNotEmpty()) client.removeGeofences(obsolete.toList()).await()
            if (added.isNotEmpty()) {
                val request = GeofencingRequest.Builder().setInitialTrigger(0)
                for (item in added) {
                    val reminder = item.reminder
                    request.addGeofence(
                        Geofence.Builder()
                            .setRequestId(item.requestId)
                            .setCircularRegion(reminder.latitude, reminder.longitude, reminder.radiusMeters.toFloat())
                            .setExpirationDuration((item.window.endMillis - now).coerceAtLeast(1))
                            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                            .build()
                    )
                }
                client.addGeofences(request.build(), callback).await()
            }
            prefs.edit().putStringSet("request_ids", current).apply()
        } catch (_: SecurityException) {
            // Permission can be revoked during registration. The next reconciliation retries.
        } catch (error: ApiException) {
            Log.w("ReminderWorker", "Geofence registration status: ${error.statusCode}")
        }
    }

    private fun scheduleWindowCheck(startMillis: Long?) {
        val context = applicationContext
        val alarm = context.getSystemService(AlarmManager::class.java)
        val callback = PendingIntent.getBroadcast(
            context, 0, Intent(context, TriggerReceiver::class.java).setAction(ReminderRuntime.WINDOW),
            PendingIntent.FLAG_IMMUTABLE
        )
        if (startMillis == null) alarm.cancel(callback)
        else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, startMillis, callback)
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(applicationContext, permission) == PERMISSION_GRANTED

    private data class ScheduledReminder(val reminder: Reminder, val window: TimeWindow) {
        val requestId: String get() = "${reminder.id}:${reminder.revision}:${window.endMillis}"
    }

    private companion object {
        val mutex = Mutex()
    }
}
