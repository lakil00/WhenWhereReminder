package com.example.whenwherereminder.domain.engine

import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.ReminderMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConditionModesTest {
    private val zone = ZoneOffset.UTC
    private val reminder = Reminder(
        title = "Synthetic reminder",
        date = LocalDate.of(2026, 1, 1),
        startTime = LocalTime.of(9, 0),
        endTime = LocalTime.of(10, 0),
        locationId = 1,
        locationName = "Synthetic place",
        latitude = 0.0,
        longitude = 0.0,
    )
    private val start = requireNotNull(RuleEngine.start(reminder, zone))

    @Test
    fun timeOnlyBecomesDueAtStartAndStaysDue() {
        val timed = reminder.copy(mode = ReminderMode.TIME)
        assertFalse(RuleEngine.timeEligible(timed, start - 1, zone))
        assertTrue(RuleEngine.timeEligible(timed, start, zone))
        assertTrue(RuleEngine.timeEligible(timed, start + 86_400_000, zone))
        assertFalse(RuleEngine.locationEligible(timed, start, zone, LocationEvidence(start, 0.0)))
    }

    @Test
    fun locationOnlyAndOrCanTriggerBeforeScheduledTime() {
        val now = start - 10_000
        val inside = LocationEvidence(now, 0.0)
        val location = reminder.copy(mode = ReminderMode.LOCATION, date = null, startTime = null)
        val either = reminder.copy(mode = ReminderMode.OR)
        assertFalse(RuleEngine.timeEligible(location, start, zone))
        assertTrue(RuleEngine.locationEligible(location, now, zone, inside))
        assertTrue(RuleEngine.locationEligible(either, now, zone, inside))
        assertFalse(RuleEngine.locationEligible(either, now, zone, LocationEvidence(now, 251.0)))
        assertFalse(RuleEngine.locationEligible(either, now, zone, LocationEvidence(now - 120_001, 0.0)))
        assertTrue(RuleEngine.timeEligible(either, start, zone))
    }

    @Test
    fun legacyAndStillRequiresFreshEvidenceWithinWindow() {
        assertFalse(RuleEngine.timeEligible(reminder, start, zone))
        assertFalse(RuleEngine.locationEligible(reminder, start, zone, null))
        assertTrue(RuleEngine.locationEligible(reminder, start, zone, LocationEvidence(start, 250.0)))
        val end = start + 3_600_000
        assertFalse(RuleEngine.locationEligible(reminder, end, zone, LocationEvidence(end, 0.0)))
        assertFalse(RuleEngine.pending(reminder.copy(notified = true)))
        assertFalse(RuleEngine.pending(reminder.copy(enabled = false)))
        assertFalse(RuleEngine.pending(reminder.copy(completed = true)))
    }
}
