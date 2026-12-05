package com.example.whenwherereminder.trigger

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.whenwherereminder.MainActivity
import com.example.whenwherereminder.R

internal class MonitoringNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.monitoring_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    fun ongoing(locating: Boolean): Notification {
        val stop = PendingIntent.getBroadcast(
            context, 0, Intent(context, TriggerReceiver::class.java).setAction(ReminderRuntime.STOP_MONITORING),
            PendingIntent.FLAG_IMMUTABLE
        )
        return builder()
            .setContentTitle(context.getString(R.string.monitoring_title))
            .setContentText(context.getString(if (locating) R.string.monitoring_active else R.string.monitoring_waiting))
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, context.getString(R.string.monitoring_stop), stop)
            .build()
    }

    @SuppressLint("MissingPermission")
    fun update(locating: Boolean) = manager.notify(ONGOING_ID, ongoing(locating))

    @SuppressLint("MissingPermission")
    fun showResume() {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        try {
            manager.notify(
                RESUME_ID,
                builder()
                    .setContentTitle(context.getString(R.string.monitoring_resume))
                    .setContentText(context.getString(R.string.monitoring_resume_detail))
                    .setAutoCancel(true)
                    .build()
            )
        } catch (_: SecurityException) {
            // Notification permission changed between the check and delivery.
        }
    }

    fun cancelResume() = manager.cancel(RESUME_ID)

    private fun builder(): NotificationCompat.Builder {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder_notification)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
    }

    companion object {
        const val CHANNEL = "location_monitoring"
        const val ONGOING_ID = 2
        private const val RESUME_ID = 3
    }
}
