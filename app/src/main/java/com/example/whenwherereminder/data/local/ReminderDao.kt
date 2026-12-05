package com.example.whenwherereminder.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY date, startTime, id")
    fun observe(): Flow<List<ReminderRow>>

    @Query("SELECT * FROM reminders ORDER BY date, startTime, id")
    suspend fun current(): List<ReminderRow>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Long): ReminderRow?

    @Insert
    suspend fun insert(row: ReminderRow): Long

    @Update
    suspend fun update(row: ReminderRow)

    @Query("UPDATE reminders SET enabled = :enabled, revision = revision + 1 WHERE id = :id AND enabled != :enabled")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE reminders SET completed = 1, revision = revision + 1 WHERE id = :id AND completed = 0")
    suspend fun complete(id: Long)

    @Query(
        """
        UPDATE reminders SET completed = 1, revision = revision + 1
        WHERE id = :id AND revision = :revision AND notified = 1 AND completed = 0
        """,
    )
    suspend fun completeIfCurrent(id: Long, revision: Long): Int

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        """
        UPDATE reminders SET notified = 1
        WHERE id = :id AND revision = :revision AND enabled = 1 AND completed = 0 AND notified = 0
        """,
    )
    suspend fun claimNotification(id: Long, revision: Long): Int

    @Query("UPDATE reminders SET notified = 0 WHERE id = :id AND revision = :revision")
    suspend fun releaseNotification(id: Long, revision: Long)
}

@Dao
internal interface LocationDao {
    @Query("SELECT * FROM locations ORDER BY name COLLATE NOCASE, id")
    fun observe(): Flow<List<LocationRow>>

    @Insert
    suspend fun insert(row: LocationRow): Long

    @Update
    suspend fun update(row: LocationRow): Int

    @Query(
        """
        DELETE FROM locations
        WHERE id = :id AND NOT EXISTS (
            SELECT 1 FROM reminders WHERE locationId = :id
        )
        """,
    )
    suspend fun deleteIfUnused(id: Long): Int
}
