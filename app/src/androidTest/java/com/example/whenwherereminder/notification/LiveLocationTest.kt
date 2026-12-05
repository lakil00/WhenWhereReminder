package com.example.whenwherereminder.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.whenwherereminder.MainActivity
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.SavedLocation
import com.example.whenwherereminder.trigger.ReminderRuntime
import com.example.whenwherereminder.trigger.MonitoringControl
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class LiveLocationTest {
    @Test
    @SuppressLint("MissingPermission")
    fun currentLocationTriggersOnlyTheMatchingReminder() = runBlocking {
        assumeTrue(
            "Run explicitly on an unlocked phone with usable location services",
            InstrumentationRegistry.getArguments().getString("liveLocation") == "true",
        )
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val permissions = listOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) + if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()
        for (permission in permissions) {
            if (context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                instrumentation.uiAutomation.grantRuntimePermission(context.packageName, permission)
            }
        }
        val repository = RoomReminderRepository.create(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val runtime = ReminderRuntime(context)
        val locationIds = mutableListOf<Long>()
        val reminderIds = mutableListOf<Long>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                val token = CancellationTokenSource()
                val fix = try {
                    val request = CurrentLocationRequest.Builder()
                        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                        .setDurationMillis(15_000)
                        .build()
                    LocationServices.getFusedLocationProviderClient(context)
                        .getCurrentLocation(request, token.token).await()
                } finally {
                    token.cancel()
                }
                checkNotNull(fix) { "The phone did not supply a current location fix" }

                suspend fun create(title: String, latitude: Double, longitude: Double): Long {
                    val locationId = repository.saveLocation(SavedLocation(name = title, latitude = latitude, longitude = longitude))
                    locationIds.add(locationId)
                    return repository.saveReminder(
                        Reminder(
                            title = title,
                            date = LocalDate.now(),
                            startTime = LocalTime.MIN,
                            endTime = LocalTime.MAX,
                            locationId = locationId,
                            locationName = title,
                            latitude = latitude,
                            longitude = longitude,
                            radiusMeters = 250,
                        ),
                    ).also(reminderIds::add)
                }

                val distantLongitude = if (fix.longitude >= 0) fix.longitude - 180 else fix.longitude + 180
                val distant = create("Live test distant", -fix.latitude, distantLongitude)
                val nearby = create("Live test nearby", fix.latitude, fix.longitude)
                scenario.onActivity { check(MonitoringControl.start(it)) }
                withTimeout(45_000) {
                    while (manager.activeNotifications.none { it.tag == "reminder:$nearby:1" }) delay(100)
                }
                assertFalse(requireNotNull(repository.getReminder(distant)).notified)
                assertFalse(manager.activeNotifications.any { it.tag == "reminder:$distant:1" })
            } finally {
                MonitoringControl.stop(context)
                for (id in reminderIds) {
                    manager.activeNotifications.filter { it.tag == "reminder:$id:1" }
                        .forEach { manager.cancel(it.tag, it.id) }
                    repository.deleteReminder(id)
                }
                for (id in locationIds) repository.deleteLocation(id)
                runtime.reconcile()
            }
        }
    }
}
