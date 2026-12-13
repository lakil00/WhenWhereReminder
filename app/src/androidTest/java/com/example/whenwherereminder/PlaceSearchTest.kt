package com.example.whenwherereminder

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.whenwherereminder.data.local.RoomReminderRepository
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaceSearchTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun findsPublicAddressAndSavesSelectedPin() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveGeocoder") == "true")
        val repository = RoomReminderRepository.create(compose.activity)
        val name = "Search test ${UUID.randomUUID()}"
        try {
            compose.onNodeWithText(label(R.string.locations)).performClick()
            compose.onNodeWithText(label(R.string.add_location)).performClick()
            field(R.string.location_name).performTextReplacement(name)
            compose.onNodeWithText(label(R.string.pick_on_map)).performScrollTo().performClick()
            compose.waitUntil(45_000) {
                compose.onAllNodesWithText(label(R.string.map_tap_hint)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(label(R.string.place_search_open)).performClick()
            field(R.string.place_search_query).performTextReplacement("10 Bayfront Avenue Singapore")
            compose.onNodeWithText(label(R.string.place_search_submit)).performClick()
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText("Bayfront", substring = true).fetchSemanticsNodes()
                    .any { !it.config.contains(androidx.compose.ui.semantics.SemanticsActions.SetText) }
            }
            compose.onNode(hasText("Bayfront", substring = true) and !hasSetTextAction()).performClick()
            compose.onNodeWithText(label(R.string.use_map_location)).performClick()
            compose.onNodeWithText(label(R.string.save)).performClick()
            compose.waitUntil(10_000) {
                runBlocking { repository.locations.first().any { it.name == name } }
            }
            val saved = runBlocking { repository.locations.first().single { it.name == name } }
            assertTrue(saved.latitude in 1.27..1.30)
            assertTrue(saved.longitude in 103.84..103.88)
            assertEquals(250, saved.radiusMeters)
        } finally {
            runBlocking {
                repository.locations.first().filter { it.name == name }.forEach {
                    repository.deleteLocation(it.id)
                }
            }
        }
    }

    private fun label(id: Int): String = compose.activity.getString(id)
    private fun field(id: Int) = compose.onNode(hasSetTextAction() and hasText(label(id)))
}
