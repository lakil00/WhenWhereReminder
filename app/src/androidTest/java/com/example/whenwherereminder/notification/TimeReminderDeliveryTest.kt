package com.example.whenwherereminder.notification

import android.Manifest
import android.app.NotificationManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.ReminderMode
import com.example.whenwherereminder.trigger.MonitoringControl
import com.example.whenwherereminder.trigger.ReminderRuntime
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimeReminderDeliveryTest {
    @Test
    fun deliversAnOverdueReminderWithMonitoringStopped() = runBlocking {
        verifyDelivery(LocalDateTime.now().minusDays(1), timeoutMillis = 20_000)
    }

    @Test
    fun alarmDeliversWithMonitoringStopped() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("timeAlarm") == "true")
        verifyDelivery(LocalDateTime.now().plusSeconds(12), timeoutMillis = 120_000)
    }

    private suspend fun verifyDelivery(scheduledAt: LocalDateTime, timeoutMillis: Long) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        MonitoringControl.stop(context)
        val repository = RoomReminderRepository.create(context)
        val notifications = ReminderNotifications(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val id = repository.saveReminder(
            Reminder(
                title = "Overdue test reminder",
                date = scheduledAt.toLocalDate(),
                startTime = scheduledAt.toLocalTime(),
                endTime = null,
                locationId = null,
                locationName = null,
                latitude = null,
                longitude = null,
                mode = ReminderMode.TIME,
            ),
        )
        try {
            val tag = "reminder:$id:1"
            ReminderRuntime(context).reconcile()
            val postedAt = withTimeout(timeoutMillis) {
                while (true) {
                    val posted = manager.activeNotifications.firstOrNull { it.tag == tag }
                    if (posted != null) return@withTimeout posted.postTime
                    delay(100)
                }
                error("Unreachable")
            }
            assertFalse(MonitoringControl.isRunning())
            assertFalse(LocalDateTime.now().isBefore(scheduledAt))
            ReminderRuntime(context).reconcile()
            delay(2_000)
            assertEquals(postedAt, manager.activeNotifications.single { it.tag == tag }.postTime)
        } finally {
            repository.deleteReminder(id)
            notifications.cancel(id, 1)
            ReminderRuntime(context).reconcile()
        }
    }
}
