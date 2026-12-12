package com.example.whenwherereminder.trigger

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.engine.RuleEngine
import com.example.whenwherereminder.domain.model.ReminderMode
import com.example.whenwherereminder.notification.ReminderNotifications
import java.time.ZoneId

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val notifications = ReminderNotifications(context)
        // A notification posted after this snapshot must survive reconciliation.
        val candidateTags = notifications.activeReminderTags()
        val repository = RoomReminderRepository.create(context)
        val reminders = repository.currentReminders()
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val pending = reminders.filter(RuleEngine::pending)
        notifications.removeObsolete(candidateTags, reminders)
        removeLegacyGeofences(context)
        val nextStart = pending.mapNotNull {
            if (it.mode == ReminderMode.AND && RuleEngine.window(it, zone) == null) null
            else RuleEngine.start(it, zone)?.takeIf { start -> start > now }
        }.minOrNull()
        scheduleWindowCheck(context, nextStart)
        for (reminder in pending) {
            if (RuleEngine.timeEligible(reminder, now, zone) && notifications.canPost()) {
                deliverReminder(repository, notifications, reminder) { current ->
                    RuleEngine.timeEligible(current, System.currentTimeMillis(), ZoneId.systemDefault())
                }
            }
        }

        MonitoringControl.requestRefresh()
        MonitoringControl.restoreDisplay(context)
        val locationPending = repository.currentReminders().any {
            RuleEngine.pending(it) && it.mode.usesLocation &&
                (it.mode != ReminderMode.AND || RuleEngine.window(it, zone)?.endMillis?.let { end -> end > now } == true)
        }
        if (locationPending && MonitoringControl.requested(context) && !MonitoringControl.isRunning()) {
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
