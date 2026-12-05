package com.example.whenwherereminder

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.whenwherereminder.data.local.RoomReminderRepository
import com.example.whenwherereminder.domain.model.SavedLocation
import com.example.whenwherereminder.trigger.ReminderRuntime
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderCrudTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun createsEditsAndDeletesReminder() {
        val suffix = UUID.randomUUID().toString()
        val originalTitle = "Test reminder $suffix"
        val editedTitle = "Edited test reminder $suffix"
        val location = SavedLocation(name = "Test location $suffix", latitude = 89.95, longitude = 0.0)
        val repository = RoomReminderRepository.create(compose.activity)
        val locationId = runBlocking { repository.saveLocation(location) }

        try {
            compose.onNodeWithContentDescription(label(R.string.new_reminder)).performClick()
            val title = compose.onNode(hasSetTextAction() and hasText(label(R.string.title)))
            title.performTextReplacement(originalTitle)
            compose.onNodeWithText(label(R.string.choose_location)).performScrollTo().performClick()
            compose.onNodeWithText(location.name).performScrollTo().performClick()
            compose.onNodeWithText(label(R.string.save)).performScrollTo().performClick()

            try {
                compose.waitUntil(10_000) {
                    runBlocking { repository.currentReminders().any { it.title == originalTitle } }
                }
            } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
                throw AssertionError(compose.onRoot().printToString(), failure)
            }
            val reminder = runBlocking {
                repository.currentReminders().single { it.title == originalTitle }
            }
            assertEquals(locationId, reminder.locationId)
            val list = compose.onNodeWithTag("reminder-list")
            val card = hasTestTag("reminder-${reminder.id}")
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("reminder-list").fetchSemanticsNodes().isNotEmpty() }
            list.performScrollToKey(reminder.id)
            compose.onNode(hasText(label(R.string.edit_reminder)) and hasAnyAncestor(card)).performClick()

            title.performTextReplacement(editedTitle)
            compose.onNodeWithText(label(R.string.save)).performScrollTo().performClick()
            compose.waitUntil(10_000) {
                runBlocking { repository.getReminder(reminder.id)?.title == editedTitle }
            }
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("reminder-list").fetchSemanticsNodes().isNotEmpty() }
            list.performScrollToKey(reminder.id)
            compose.onNode(hasText(editedTitle) and hasAnyAncestor(card)).assertIsDisplayed()

            compose.onNode(hasText(label(R.string.more_actions)) and hasAnyAncestor(card)).performClick()
            compose.onNodeWithText(label(R.string.delete)).performClick()
            compose.onNodeWithText(label(R.string.delete_reminder)).assertIsDisplayed()
            compose.onNodeWithText(label(R.string.delete)).performClick()
            compose.waitUntil(10_000) { runBlocking { repository.getReminder(reminder.id) == null } }
        } finally {
            runBlocking {
                repository.currentReminders().filter { it.locationId == locationId }.forEach {
                    repository.deleteReminder(it.id)
                }
                repository.deleteLocation(locationId)
            }
            ReminderRuntime(compose.activity).reconcile()
        }
    }

    private fun label(id: Int): String = compose.activity.getString(id)
}
