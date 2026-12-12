package com.example.whenwherereminder.notification

import android.app.NotificationManager
import android.os.Build
import android.util.Log
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.whenwherereminder.MainActivity
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.ReminderMode
import com.example.whenwherereminder.domain.model.SavedLocation
import com.example.whenwherereminder.trigger.ReminderRuntime
import com.example.whenwherereminder.trigger.MonitoringControl
import com.example.whenwherereminder.trigger.MonitoringNotifications
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class EmulatorBackgroundTest {
    @Test
    fun prepareRestorationProbe() = runBlocking {
        val mode = InstrumentationRegistry.getArguments().getString("restorationProbe")
        assumeTrue(mode == "prepare" || mode == "cleanup")
        check(Build.FINGERPRINT.contains("generic") || Build.HARDWARE.contains("ranchu"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = RoomReminderRepository.create(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val label = "Emulator restoration probe"
        for (reminder in repository.currentReminders().filter { it.title == label }) {
            repository.deleteReminder(reminder.id)
            repository.deleteLocation(requireNotNull(reminder.locationId))
            manager.cancel("reminder:${reminder.id}:${reminder.revision}", 1)
        }

        if (mode == "cleanup") MonitoringControl.stop(context)
        if (mode == "prepare") {
            val location = SavedLocation(name = label, latitude = 1.29, longitude = 103.83)
            val locationId = repository.saveLocation(location)
            val start = LocalDateTime.now().plusSeconds(90).withNano(0)
            val reminderId = repository.saveReminder(
                Reminder(
                    title = label,
                    date = start.toLocalDate(),
                    startTime = start.toLocalTime(),
                    endTime = start.toLocalTime().plusMinutes(20),
                    locationId = locationId,
                    locationName = label,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    radiusMeters = 250,
                ),
            )
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { check(MonitoringControl.start(it)) }
                withTimeout(10_000) {
                    while (manager.activeNotifications.none { it.id == MonitoringNotifications.ONGOING_ID }) delay(100)
                }
            }
            Log.i("WWRBackgroundProbe", "RESTORATION_READY id=$reminderId start=$start")
        }
        ReminderRuntime(context).reconcile()
    }

    @Test
    fun observeBackgroundDelivery(): Unit = runBlocking {
        val mode = InstrumentationRegistry.getArguments().getString("backgroundCase")
        assumeTrue(mode in setOf("entry", "window", "location", "or"))
        check(Build.FINGERPRINT.contains("generic") || Build.HARDWARE.contains("ranchu"))
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = context.getSystemService(NotificationManager::class.java)
        val repository = RoomReminderRepository.create(context)
        val notificationRuntime = ReminderRuntime(context)
        val location = SavedLocation(name = "Emulator target", latitude = 1.29, longitude = 103.83)
        val locationId = repository.saveLocation(location)
        val condition = when (mode) {
            "location" -> ReminderMode.LOCATION
            "or" -> ReminderMode.OR
            else -> ReminderMode.AND
        }
        val start = LocalDateTime.now().plusSeconds(
            when (mode) {
                "or" -> 45
                "window" -> 90
                else -> -60
            },
        ).withNano(0)
        val reminderId = repository.saveReminder(
            Reminder(
                title = "Emulator background probe",
                date = start.toLocalDate().takeIf { condition.usesTime },
                startTime = start.toLocalTime().takeIf { condition.usesTime },
                endTime = start.toLocalTime().plusMinutes(20).takeIf { condition == ReminderMode.AND },
                mode = condition,
                locationId = locationId,
                locationName = location.name,
                latitude = location.latitude,
                longitude = location.longitude,
                radiusMeters = 250,
            ),
        )
        val tag = "reminder:$reminderId:1"
        fun posted() = manager.activeNotifications.any { it.tag == tag }
        try {
            val scenario = ActivityScenario.launch(MainActivity::class.java)
            scenario.use {
                scenario.onActivity { check(MonitoringControl.start(it)) }
                val ongoing = withTimeout(10_000) {
                    var status = manager.activeNotifications.firstOrNull { it.id == MonitoringNotifications.ONGOING_ID }
                    while (status == null) {
                        delay(100)
                        status = manager.activeNotifications.firstOrNull { it.id == MonitoringNotifications.ONGOING_ID }
                    }
                    status.notification
                }
                assertTrue(ongoing.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
                delay(3_000)
                check(!posted()) { "Notification already posted before backgrounding" }
                ParcelFileDescriptor.AutoCloseInputStream(
                    instrumentation.uiAutomation.executeShellCommand("input keyevent KEYCODE_HOME"),
                ).use { it.readBytes() }
                delay(2_000)
                Log.i("WWRBackgroundProbe", "BACKGROUND_READY mode=$mode start=$start")
                withTimeout(if (mode == "window") 180_000 else 60_000) {
                    while (!posted()) delay(350)
                }
                if (condition == ReminderMode.OR) {
                    check(LocalDateTime.now() < start) { "OR notification did not precede its scheduled time" }
                    val postedAt = manager.activeNotifications.single { it.tag == tag }.postTime
                    delay(java.time.Duration.between(LocalDateTime.now(), start).toMillis().coerceAtLeast(0) + 500)
                    notificationRuntime.reconcile()
                    delay(2_000)
                    check(manager.activeNotifications.single { it.tag == tag }.postTime == postedAt)
                }
                ongoing.actions.single().actionIntent.send()
                withTimeout(10_000) {
                    while (manager.activeNotifications.any { it.id == MonitoringNotifications.ONGOING_ID }) delay(100)
                }
                Log.i("WWRBackgroundProbe", "BACKGROUND_RESULT mode=$mode delivered=true stopped=true")
            }
        } finally {
            MonitoringControl.stop(context)
            manager.cancel(tag, 1)
            repository.deleteReminder(reminderId)
            repository.deleteLocation(locationId)
            notificationRuntime.reconcile()
        }
    }
}
