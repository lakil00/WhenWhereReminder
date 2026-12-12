package com.example.whenwherereminder.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.SavedLocation
import com.example.whenwherereminder.domain.repository.ReminderRepository
import kotlinx.coroutines.flow.map

internal class RoomReminderRepository(
    private val database: ReminderDatabase,
) : ReminderRepository {
    private val reminderDao = database.reminders()
    private val locationDao = database.locations()

    override val reminders = reminderDao.observe().map { rows -> rows.map(ReminderRow::toReminder) }
    override val locations = locationDao.observe().map { rows -> rows.map(LocationRow::toSavedLocation) }

    override suspend fun currentReminders() = reminderDao.current().map(ReminderRow::toReminder)

    override suspend fun getReminder(id: Long) = reminderDao.get(id)?.toReminder()

    override suspend fun saveReminder(reminder: Reminder): Long = database.withTransaction {
        val candidate = reminder.toRow().copy(notified = false)
        if (reminder.id == 0L) {
            reminderDao.insert(candidate.copy(completed = false, revision = 1))
        } else {
            val stored = checkNotNull(reminderDao.get(reminder.id))
            reminderDao.update(
                candidate.copy(
                    enabled = stored.enabled,
                    completed = stored.completed,
                    revision = stored.revision + 1,
                ),
            )
            reminder.id
        }
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) = reminderDao.setEnabled(id, enabled)

    override suspend fun completeReminder(id: Long) = reminderDao.complete(id)

    override suspend fun completeReminder(id: Long, revision: Long) =
        reminderDao.completeIfCurrent(id, revision) == 1

    override suspend fun deleteReminder(id: Long) = reminderDao.delete(id)

    override suspend fun saveLocation(location: SavedLocation): Long {
        if (location.id == 0L) return locationDao.insert(location.toRow())
        check(locationDao.update(location.toRow()) == 1)
        return location.id
    }

    override suspend fun deleteLocation(id: Long) = locationDao.deleteIfUnused(id) == 1

    override suspend fun claimNotification(id: Long, revision: Long) =
        reminderDao.claimNotification(id, revision) == 1

    override suspend fun releaseNotification(id: Long, revision: Long) =
        reminderDao.releaseNotification(id, revision)

    companion object {
        @Volatile
        private var instance: ReminderRepository? = null

        fun create(context: Context): ReminderRepository =
            instance ?: synchronized(this) {
                instance ?: RoomReminderRepository(
                    Room.databaseBuilder(
                        context.applicationContext,
                        ReminderDatabase::class.java,
                        "reminders.db",
                    ).addMigrations(MIGRATION_1_2).build(),
                ).also { instance = it }
            }
    }
}
