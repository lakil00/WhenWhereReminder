package com.example.whenwherereminder.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.whenwherereminder.MainActivity
import com.example.whenwherereminder.R
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.trigger.ReminderRuntime
import com.example.whenwherereminder.trigger.TriggerReceiver

internal class ReminderNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    fun canPost(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)

    @SuppressLint("MissingPermission")
    fun post(reminder: Reminder): Boolean {
        if (!canPost()) return false
        val tag = tag(reminder)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .setData(Uri.parse("whenwhere://reminders/${reminder.id}"))
                .putExtra(MainActivity.EXTRA_REMINDER_ID, reminder.id.toString())
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val complete = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, TriggerReceiver::class.java)
                .setAction(ReminderRuntime.COMPLETE)
                .setData(Uri.parse("whenwhere://complete/${reminder.id}/${reminder.revision}"))
                .putExtra(ReminderRuntime.REMINDER_ID, reminder.id)
                .putExtra(ReminderRuntime.REMINDER_REVISION, reminder.revision),
            PendingIntent.FLAG_IMMUTABLE
        )
        val detail = when {
            reminder.locationName == null -> reminder.description
            reminder.description.isBlank() -> reminder.locationName
            else -> context.getString(R.string.reminder_notification_detail, reminder.description, reminder.locationName)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder_notification)
            .setContentTitle(reminder.title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, context.getString(R.string.reminder_mark_complete), complete)
            .build()
        return try {
            manager.notify(tag, NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun activeReminderTags(): List<String> =
        manager.activeNotifications.mapNotNull { it.tag?.takeIf { tag -> tag.startsWith(TAG_PREFIX) } }

    fun removeObsolete(candidateTags: List<String>, reminders: List<Reminder>) {
        val activeTags = reminders.asSequence()
            .filter { it.enabled && it.notified && !it.completed }
            .map(::tag).toSet()
        for (tag in candidateTags) {
            if (tag !in activeTags) manager.cancel(tag, NOTIFICATION_ID)
        }
    }

    fun cancel(id: Long, revision: Long) {
        manager.cancel(tag(id, revision), NOTIFICATION_ID)
    }

    private fun tag(reminder: Reminder): String = tag(reminder.id, reminder.revision)

    private fun tag(id: Long, revision: Long): String = "$TAG_PREFIX$id:$revision"

    companion object {
        const val CHANNEL = "reminders"
        private const val NOTIFICATION_ID = 1
        private const val TAG_PREFIX = "reminder:"
    }
}
