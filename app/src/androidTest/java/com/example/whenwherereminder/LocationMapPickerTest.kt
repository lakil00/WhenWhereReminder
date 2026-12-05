package com.example.whenwherereminder

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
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
class LocationMapPickerTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun selectsPinAndSavesRadius() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveMap") == "true")
        val repository = RoomReminderRepository.create(compose.activity)
        val name = "Map test ${UUID.randomUUID()}"
        try {
            compose.onNodeWithText(label(R.string.locations)).performClick()
            compose.onNodeWithText(label(R.string.add_location)).performClick()
            field(R.string.location_name).performTextReplacement(name)
            compose.onNodeWithText(label(R.string.pick_on_map)).performScrollTo().performClick()
            compose.waitUntil(45_000) {
                compose.onAllNodes(hasText(label(R.string.map_tap_hint))).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(label(R.string.use_map_location)).assertIsNotEnabled()
            compose.onNodeWithTag("location_map").performTouchInput { click(center + Offset(32f, -32f)) }
            field(R.string.radius_meters).performTextReplacement("420")
            compose.onNodeWithText(label(R.string.use_map_location)).performClick()
            compose.onNodeWithText(label(R.string.save)).performClick()
            compose.waitUntil(10_000) {
                runBlocking { repository.locations.first().any { it.name == name } }
            }
            val saved = runBlocking { repository.locations.first().single { it.name == name } }
            assertEquals(420, saved.radiusMeters)
            assertTrue(saved.latitude in -90.0..90.0)
            assertTrue(saved.longitude in -180.0..180.0)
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
