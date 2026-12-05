package com.example.whenwherereminder.trigger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.SystemClock
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.notification.ReminderNotifications
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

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

    internal fun enqueue(repair: Boolean = false): Operation {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(workDataOf(REPAIR to repair))
            .build()
        return work.enqueueUniqueWork("reminder-events", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    internal fun retryLocation() {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(45, TimeUnit.SECONDS)
            .setInputData(workDataOf(REPAIR to false, LOCATION_RETRY to true))
            .build()
        work.enqueueUniqueWork("reminder-location-retry", ExistingWorkPolicy.KEEP, request)
    }

    internal companion object {
        private val latestEntryFix = AtomicReference<Location?>()

        fun rememberEntryFix(fix: Location) {
            latestEntryFix.updateAndGet { previous ->
                if (previous == null || fix.elapsedRealtimeNanos >= previous.elapsedRealtimeNanos) fix else previous
            }
        }

        fun takeEntryFix(): Location? = latestEntryFix.getAndSet(null)?.takeIf {
            SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos in 0..30_000_000_000L
        }

        const val WINDOW = "com.example.whenwherereminder.WINDOW"
        const val GEOFENCE = "com.example.whenwherereminder.GEOFENCE"
        const val COMPLETE = "com.example.whenwherereminder.COMPLETE"
        const val REMINDER_ID = "id"
        const val REMINDER_REVISION = "revision"
        const val REPAIR = "repair"
        const val LOCATION_RETRY = "location_retry"
    }
}

class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> finishAfter(ReminderRuntime(context).enqueue(repair = true))
        }
    }
}

class TriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val runtime = ReminderRuntime(context)
        when (intent.action) {
            ReminderRuntime.WINDOW -> finishAfter(runtime.enqueue())
            ReminderRuntime.GEOFENCE -> {
                val event = GeofencingEvent.fromIntent(intent) ?: return
                if (event.hasError()) {
                    finishAfter(runtime.enqueue(repair = true))
                } else if (event.geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER) {
                    event.triggeringLocation?.let { ReminderRuntime.rememberEntryFix(it) }
                    finishAfter(runtime.enqueue())
                }
            }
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
