package com.example.whenwherereminder.trigger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.notification.ReminderNotifications
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

class ReminderRuntime(context: Context) {
    private val work = WorkManager.getInstance(context.applicationContext)

    fun reconcile() {
        enqueue()
        work.enqueueUniquePeriodicWork(
            "reminder-repair",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderWorker>(30, TimeUnit.MINUTES)
                .setInitialDelay(30, TimeUnit.MINUTES).build()
        )
    }

    internal fun enqueue(): Operation =
        work.enqueueUniqueWork(
            "reminder-events", ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<ReminderWorker>().build()
        )

    internal companion object {
        const val WINDOW = "com.example.whenwherereminder.WINDOW"
        const val STOP_MONITORING = "com.example.whenwherereminder.STOP_MONITORING"
        const val COMPLETE = "com.example.whenwherereminder.COMPLETE"
        const val REMINDER_ID = "id"
        const val REMINDER_REVISION = "revision"
    }
}

class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> finishAfter(ReminderRuntime(context).enqueue())
        }
    }
}

class TriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val runtime = ReminderRuntime(context)
        when (intent.action) {
            ReminderRuntime.WINDOW -> finishAfter(runtime.enqueue())
            ReminderRuntime.STOP_MONITORING -> MonitoringControl.stop(context)
            ReminderRuntime.COMPLETE -> {
                val id = intent.getLongExtra(ReminderRuntime.REMINDER_ID, 0)
                val revision = intent.getLongExtra(ReminderRuntime.REMINDER_REVISION, 0)
                if (id > 0 && revision > 0) complete(context, runtime, id, revision)
            }
        }
    }

    private fun complete(context: Context, runtime: ReminderRuntime, id: Long, revision: Long) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000) {
                    if (RoomReminderRepository.create(context).completeReminder(id, revision)) {
                        ReminderNotifications(context).cancel(id, revision)
                        runtime.reconcile()
                    }
                }
            } finally {
                result.finish()
            }
        }
    }
}

private fun BroadcastReceiver.finishAfter(operation: Operation) {
    val result = goAsync()
    operation.result.addListener({ result.finish() }, Runnable::run)
}
