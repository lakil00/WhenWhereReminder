package com.example.whenwherereminder.trigger

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.engine.TimeWindow
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.notification.ReminderNotifications
import java.time.ZoneId

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val notifications = ReminderNotifications(context)
        // A notification posted after this snapshot must survive reconciliation.
        val candidateTags = notifications.activeReminderTags()
        val reminders = RoomReminderRepository.create(context).currentReminders()
        val now = System.currentTimeMillis()
        val pending = reminders.pendingWindows(now)
        notifications.removeObsolete(candidateTags, reminders)
        removeLegacyGeofences(context)
        scheduleWindowCheck(context, pending.filter { it.window.startMillis > now }.minOfOrNull { it.window.startMillis })

        MonitoringControl.requestRefresh()
        MonitoringControl.restoreDisplay(context)
        if (pending.isNotEmpty() && MonitoringControl.requested(context) && !MonitoringControl.isRunning()) {
            MonitoringNotifications(context).showResume()
        }
        return Result.success()
    }

    private fun removeLegacyGeofences(context: Context) {
        val callback = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, TriggerReceiver::class.java).setAction("com.example.whenwherereminder.GEOFENCE"),
            PendingIntent.FLAG_NO_CREATE or
                if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        )
        callback?.cancel()
    }

    private fun scheduleWindowCheck(context: Context, startMillis: Long?) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val callback = PendingIntent.getBroadcast(
            context, 0, Intent(context, TriggerReceiver::class.java).setAction(ReminderRuntime.WINDOW),
            PendingIntent.FLAG_IMMUTABLE
        )
        if (startMillis == null) alarm.cancel(callback)
        else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, startMillis, callback)
    }
}

internal data class ScheduledReminder(val reminder: Reminder, val window: TimeWindow)

internal fun List<Reminder>.pendingWindows(now: Long): List<ScheduledReminder> {
    val zone = ZoneId.systemDefault()
    return mapNotNull { reminder ->
        if (!reminder.enabled || reminder.completed || reminder.notified) return@mapNotNull null
        val window = TimeWindow.resolve(reminder.date, reminder.startTime, reminder.endTime, zone)
            ?: return@mapNotNull null
        if (window.endMillis > now) ScheduledReminder(reminder, window) else null
    }
}
