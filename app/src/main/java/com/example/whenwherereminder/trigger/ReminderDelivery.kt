package com.example.whenwherereminder.trigger

import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.repository.ReminderRepository
import com.example.whenwherereminder.notification.ReminderNotifications
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal suspend fun deliverReminder(
    repository: ReminderRepository,
    notifications: ReminderNotifications,
    reminder: Reminder,
    eligible: (Reminder) -> Boolean,
) = withContext(NonCancellable) {
    if (!eligible(reminder) || !repository.claimNotification(reminder.id, reminder.revision)) return@withContext

    var posted = false
    try {
        val current = repository.getReminder(reminder.id)
        if (current?.revision == reminder.revision && current.enabled && !current.completed &&
            current.notified && eligible(current)
        ) {
            posted = notifications.post(current)
        }
    } finally {
        if (!posted) repository.releaseNotification(reminder.id, reminder.revision)
    }
}
