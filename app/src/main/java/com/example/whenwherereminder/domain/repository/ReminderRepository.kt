package com.example.whenwherereminder.domain.repository

import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.SavedLocation
import kotlinx.coroutines.flow.Flow

interface ReminderRepository {
    val reminders: Flow<List<Reminder>>
    val locations: Flow<List<SavedLocation>>

    suspend fun currentReminders(): List<Reminder>
    suspend fun getReminder(id: Long): Reminder?
    suspend fun saveReminder(reminder: Reminder): Long
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun completeReminder(id: Long)
    suspend fun completeReminder(id: Long, revision: Long): Boolean
    suspend fun deleteReminder(id: Long)

    suspend fun saveLocation(location: SavedLocation): Long
    suspend fun deleteLocation(id: Long): Boolean

    suspend fun claimNotification(id: Long, revision: Long): Boolean
    suspend fun releaseNotification(id: Long, revision: Long)
}
