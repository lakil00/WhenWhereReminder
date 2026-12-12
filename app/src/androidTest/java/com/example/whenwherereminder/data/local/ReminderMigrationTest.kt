package com.example.whenwherereminder.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.whenwherereminder.domain.model.ReminderMode
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderMigrationTest {
    @Test
    fun preservesExistingReminderAsAnd() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        try {
            context.openOrCreateDatabase(name, 0, null).use { legacy ->
                legacy.execSQL(
                    "CREATE TABLE locations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, radiusMeters INTEGER NOT NULL)",
                )
                legacy.execSQL(
                    """
                    CREATE TABLE reminders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL, description TEXT NOT NULL,
                        date INTEGER NOT NULL, startTime INTEGER NOT NULL, endTime INTEGER NOT NULL,
                        locationId INTEGER NOT NULL, locationName TEXT NOT NULL, latitude REAL NOT NULL,
                        longitude REAL NOT NULL, radiusMeters INTEGER NOT NULL, enabled INTEGER NOT NULL,
                        notified INTEGER NOT NULL, completed INTEGER NOT NULL, revision INTEGER NOT NULL,
                        FOREIGN KEY(locationId) REFERENCES locations(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent(),
                )
                legacy.execSQL("CREATE INDEX index_reminders_locationId ON reminders (locationId)")
                legacy.execSQL("INSERT INTO locations VALUES (9, 'Synthetic place', 0, 0, 300)")
                legacy.execSQL("INSERT INTO reminders VALUES (12, 'Existing reminder', '', 21000, 0, 3600000000000, 9, 'Synthetic place', 0, 0, 300, 1, 1, 0, 7)")
                legacy.version = 1
            }
            val database = Room.databaseBuilder(context, ReminderDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2).build()
            try {
                val repository = RoomReminderRepository(database)
                val reminder = requireNotNull(repository.getReminder(12))
                assertEquals(ReminderMode.AND, reminder.mode)
                assertEquals(LocalDate.ofEpochDay(21000), reminder.date)
                assertEquals(LocalTime.MIDNIGHT, reminder.startTime)
                assertEquals(LocalTime.of(1, 0), reminder.endTime)
                assertEquals(9L, reminder.locationId)
                assertEquals(300, reminder.radiusMeters)
                assertEquals(7L, reminder.revision)
                assertTrue(reminder.enabled)
                assertTrue(reminder.notified)
                assertFalse(reminder.completed)
                assertFalse(repository.deleteLocation(9))
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
        Unit
    }
}
