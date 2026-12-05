package com.example.whenwherereminder.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.SavedLocation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class ReminderNotificationsTest {
    @Test
    fun postsReminderDetailsAndCompletesThroughNotificationAction() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }

        val repository = RoomReminderRepository.create(context)
        val locationId = repository.saveLocation(SavedLocation(name = "Test station", latitude = 0.0, longitude = 0.0))
        try {
            val id = repository.saveReminder(
                Reminder(
                    title = "Test reminder",
                    description = "Test description",
                    date = LocalDate.now().plusDays(1),
                    startTime = LocalTime.of(17, 0),
                    endTime = LocalTime.of(23, 0),
                    locationId = locationId,
                    locationName = "Test station",
                    latitude = 0.0,
                    longitude = 0.0,
                    radiusMeters = 250,
                ),
            )
            val reminder = requireNotNull(repository.getReminder(id))
            val manager = context.getSystemService(NotificationManager::class.java)
            val tag = "reminder:$id:${reminder.revision}"
            try {
                val notifications = ReminderNotifications(context)
                val cleanupCandidates = notifications.activeReminderTags().filter { it == tag }
                assertTrue(repository.claimNotification(id, reminder.revision))
                assertTrue(notifications.post(reminder))

                val posted = withTimeout(5_000) {
                    var entry = manager.activeNotifications.firstOrNull { it.tag == tag }
                    while (entry == null) {
                        delay(50)
                        entry = manager.activeNotifications.firstOrNull { it.tag == tag }
                    }
                    entry.notification
                }
                assertEquals("Test reminder", posted.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
                assertEquals(
                    "Test description\nTest station",
                    posted.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString(),
                )
                notifications.removeObsolete(cleanupCandidates, listOf(reminder))
                delay(250)
                assertTrue(manager.activeNotifications.any { it.tag == tag })
                posted.actions.single().actionIntent.send()
                withTimeout(20_000) {
                    while (repository.getReminder(id)?.completed != true ||
                        manager.activeNotifications.any { it.tag == tag }
                    ) {
                        delay(100)
                    }
                }
            } finally {
                manager.activeNotifications.filter { it.tag == tag }.forEach { manager.cancel(it.tag, it.id) }
                repository.deleteReminder(id)
            }
        } finally {
            repository.deleteLocation(locationId)
        }
        Unit
    }
}
