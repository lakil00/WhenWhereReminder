package com.example.whenwherereminder.domain.engine

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {
    private val window = TimeWindow(startMillis = 1_000_000L, endMillis = 2_000_000L)
    private val inside = LocationEvidence(observedAtMillis = window.startMillis, distanceMeters = 100.0)
    private val outside = inside.copy(distanceMeters = 251.0)

    @Test
    fun eligibleTimeAndLocationTrigger() {
        assertTrue(evaluate(window.startMillis + 5_000, inside))
    }

    @Test
    fun eligibleTimeAndOutsideLocationDoNotTrigger() {
        assertFalse(evaluate(window.startMillis + 5_000, outside))
    }

    @Test
    fun earlyEntryInsideDoesNotTrigger() {
        val early = window.startMillis - 1
        assertFalse(evaluate(early, inside.copy(observedAtMillis = early)))
    }

    @Test
    fun ineligibleTimeAndOutsideLocationDoNotTrigger() {
        val early = window.startMillis - 1
        assertFalse(evaluate(early, outside.copy(observedAtMillis = early)))
    }

    @Test
    fun notifiedReminderDoesNotTriggerAgain() {
        assertFalse(evaluate(window.startMillis, inside, notified = true))
    }

    @Test
    fun completedReminderDoesNotTrigger() {
        assertFalse(evaluate(window.startMillis, inside, completed = true))
    }

    @Test
    fun disabledReminderDoesNotTrigger() {
        assertFalse(evaluate(window.startMillis, inside, enabled = false))
    }

    @Test
    fun expiryIsExclusiveEvenForFreshInsideLocation() {
        assertTrue(evaluate(window.endMillis - 1, inside.copy(observedAtMillis = window.endMillis - 1)))
        assertFalse(evaluate(window.endMillis, inside.copy(observedAtMillis = window.endMillis)))
        assertFalse(evaluate(window.endMillis + 1, inside.copy(observedAtMillis = window.endMillis + 1)))
    }

    @Test
    fun freshInsideObservationMakesReminderEligibleAtStart() {
        val beforeStart = inside.copy(observedAtMillis = window.startMillis - 1)
        assertTrue(evaluate(window.startMillis, beforeStart))
    }

    @Test
    fun editingWindowRequiresNewEligibilityAfterDeliveryStateReset() {
        assertFalse(evaluate(window.startMillis, inside, notified = true))

        val updatedWindow = TimeWindow(startMillis = 3_000_000L, endMillis = 4_000_000L)
        assertFalse(evaluate(window.startMillis, inside, timeWindow = updatedWindow))
        val updatedFix = inside.copy(observedAtMillis = updatedWindow.startMillis)
        assertTrue(evaluate(updatedWindow.startMillis, updatedFix, timeWindow = updatedWindow))
    }

    @Test
    fun staleMissingAndFutureLocationEvidenceDoNotTrigger() {
        val now = window.startMillis + 120_001
        assertTrue(evaluate(now, inside.copy(observedAtMillis = now - 120_000)))
        assertFalse(evaluate(now, inside))
        assertFalse(evaluate(now, null))
        assertFalse(evaluate(now, inside.copy(observedAtMillis = now + 1)))
    }

    @Test
    fun radiusBoundaryIsInclusiveAndInvalidDistanceIsRejected() {
        assertTrue(evaluate(window.startMillis, inside.copy(distanceMeters = 250.0)))
        assertFalse(evaluate(window.startMillis, inside.copy(distanceMeters = -1.0)))
        assertFalse(evaluate(window.startMillis, inside.copy(distanceMeters = Double.NaN)))
    }

    @Test
    fun rejectsEqualAndOvernightTimes() {
        val date = LocalDate.of(2026, 12, 7)
        val zone = ZoneId.of("Asia/Singapore")
        assertNull(TimeWindow.resolve(date, LocalTime.NOON, LocalTime.NOON, zone))
        assertNull(TimeWindow.resolve(date, LocalTime.of(23, 0), LocalTime.of(2, 0), zone))
    }

    @Test
    fun resolvesDeviceLocalTimeToInstant() {
        val date = LocalDate.of(2026, 12, 7)
        val zone = ZoneId.of("Asia/Singapore")
        val resolved = TimeWindow.resolve(date, LocalTime.of(17, 0), LocalTime.of(23, 0), zone)
        assertEquals(
            TimeWindow(
                Instant.parse("2026-12-07T09:00:00Z").toEpochMilli(),
                Instant.parse("2026-12-07T15:00:00Z").toEpochMilli(),
            ),
            resolved,
        )
    }

    @Test
    fun missingLocalTimesClampToTransitionAndCollapsedWindowsAreInvalid() {
        val date = LocalDate.of(2026, 3, 8)
        val zone = ZoneId.of("America/New_York")
        val start = LocalTime.of(2, 15)
        val resolved = TimeWindow.resolve(date, start, LocalTime.of(3, 30), zone)
        assertEquals(
            TimeWindow(
                Instant.parse("2026-03-08T07:00:00Z").toEpochMilli(),
                Instant.parse("2026-03-08T07:30:00Z").toEpochMilli(),
            ),
            resolved,
        )
        assertNull(TimeWindow.resolve(date, start, LocalTime.of(2, 45), zone))
    }

    @Test
    fun repeatedLocalTimesUseTheEarlierOffset() {
        val date = LocalDate.of(2026, 11, 1)
        val zone = ZoneId.of("America/New_York")
        val resolved = TimeWindow.resolve(date, LocalTime.of(1, 15), LocalTime.of(1, 45), zone)
        assertEquals(
            TimeWindow(
                Instant.parse("2026-11-01T05:15:00Z").toEpochMilli(),
                Instant.parse("2026-11-01T05:45:00Z").toEpochMilli(),
            ),
            resolved,
        )
    }

    private fun evaluate(
        nowMillis: Long,
        evidence: LocationEvidence?,
        enabled: Boolean = true,
        notified: Boolean = false,
        completed: Boolean = false,
        timeWindow: TimeWindow = window,
    ): Boolean = RuleEngine.evaluate(
        window = timeWindow,
        nowMillis = nowMillis,
        enabled = enabled,
        notified = notified,
        completed = completed,
        radiusMeters = 250,
        evidence = evidence,
    )
}
