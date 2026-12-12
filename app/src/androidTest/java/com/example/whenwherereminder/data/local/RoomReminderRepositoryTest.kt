package com.example.whenwherereminder.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.SavedLocation
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RoomReminderRepositoryTest {
    private lateinit var context: Context
    private lateinit var databaseName: String
    private lateinit var database: ReminderDatabase
    private lateinit var repository: RoomReminderRepository

    @Before
    fun openDatabase() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        databaseName = "test-reminders-${UUID.randomUUID()}.db"
        reopenDatabase()
    }

    @After
    fun cleanUp() {
        database.close()
        context.deleteDatabase(databaseName)
    }

    @Test
    fun reminderAndLocationSurviveReopeningDatabase() = runBlocking {
        val reminder = createReminder()

        database.close()
        reopenDatabase()

        assertEquals(reminder, repository.currentReminders().single())
        assertEquals(reminder.locationId, repository.locations.first().single().id)
        assertFalse(repository.deleteLocation(requireNotNull(reminder.locationId)))
        repository.deleteReminder(reminder.id)
        assertTrue(repository.deleteLocation(requireNotNull(reminder.locationId)))
    }

    @Test
    fun onlyOneConcurrentClaimSucceedsAndEditsInvalidateOldActions() = runBlocking {
        val original = createReminder()
        val results = List(4) {
            async { repository.claimNotification(original.id, original.revision) }
        }.awaitAll()
        assertEquals(1, results.count { it })
        assertTrue(requireNotNull(repository.getReminder(original.id)).notified)

        repository.saveReminder(original.copy(title = "Edited test reminder"))
        val edited = requireNotNull(repository.getReminder(original.id))
        assertEquals(original.revision + 1, edited.revision)
        assertFalse(edited.notified)
        assertFalse(repository.claimNotification(original.id, original.revision))
        assertFalse(repository.completeReminder(original.id, original.revision))

        assertTrue(repository.claimNotification(edited.id, edited.revision))
        assertTrue(repository.completeReminder(edited.id, edited.revision))
        val completed = requireNotNull(repository.getReminder(edited.id))
        assertTrue(completed.completed)
        assertFalse(repository.claimNotification(completed.id, completed.revision))
    }

    private fun reopenDatabase() {
        database = Room.databaseBuilder(context, ReminderDatabase::class.java, databaseName).build()
        repository = RoomReminderRepository(database)
    }

    private suspend fun createReminder(): Reminder {
        val location = SavedLocation(name = "Test location", latitude = 0.0, longitude = 0.0)
        val locationId = repository.saveLocation(location)
        val id = repository.saveReminder(
            Reminder(
                title = "Test reminder",
                date = LocalDate.of(2030, 1, 1),
                startTime = LocalTime.of(17, 0),
                endTime = LocalTime.of(23, 0),
                locationId = locationId,
                locationName = location.name,
                latitude = location.latitude,
                longitude = location.longitude,
                radiusMeters = location.radiusMeters,
            ),
        )
        return requireNotNull(repository.getReminder(id))
    }
}
