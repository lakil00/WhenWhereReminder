package com.example.whenwherereminder.domain.engine

import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.ReminderMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class TimeWindow(val startMillis: Long, val endMillis: Long) {
    init {
        require(startMillis < endMillis)
    }

    operator fun contains(nowMillis: Long): Boolean =
        nowMillis >= startMillis && nowMillis < endMillis

    companion object {
        fun resolve(date: LocalDate, start: LocalTime, end: LocalTime, zone: ZoneId): TimeWindow? {
            if (start >= end) return null

            val startMillis = date.atTime(start).resolveMillis(zone)
            val endMillis = date.atTime(end).resolveMillis(zone)
            if (startMillis >= endMillis) return null

            return TimeWindow(startMillis, endMillis)
        }

        fun resolveStart(date: LocalDate, start: LocalTime, zone: ZoneId): Long =
            date.atTime(start).resolveMillis(zone)

        private fun LocalDateTime.resolveMillis(zone: ZoneId): Long {
            // A missing wall time begins at the first valid instant after the gap.
            val transition = zone.rules.getTransition(this)
            if (transition?.isGap == true) return transition.instant.toEpochMilli()

            // In an overlap, use the first occurrence of each ambiguous boundary.
            return atZone(zone).toInstant().toEpochMilli()
        }
    }
}

data class LocationEvidence(val observedAtMillis: Long, val distanceMeters: Double)

object RuleEngine {
    private const val MAX_LOCATION_AGE_MILLIS = 120_000L

    fun window(reminder: Reminder, zone: ZoneId): TimeWindow? {
        return TimeWindow.resolve(
            reminder.date ?: return null,
            reminder.startTime ?: return null,
            reminder.endTime ?: return null,
            zone,
        )
    }

    fun start(reminder: Reminder, zone: ZoneId): Long? {
        if (!reminder.mode.usesTime) return null
        return TimeWindow.resolveStart(reminder.date ?: return null, reminder.startTime ?: return null, zone)
    }

    fun pending(reminder: Reminder): Boolean = reminder.enabled && !reminder.completed && !reminder.notified

    fun timeEligible(reminder: Reminder, now: Long, zone: ZoneId): Boolean =
        (reminder.mode == ReminderMode.TIME || reminder.mode == ReminderMode.OR) &&
            start(reminder, zone)?.let { now >= it } == true

    fun locationMayTrigger(reminder: Reminder, now: Long, zone: ZoneId): Boolean =
        reminder.mode.usesLocation && (reminder.mode != ReminderMode.AND || window(reminder, zone)?.contains(now) == true)

    fun locationEligible(reminder: Reminder, now: Long, zone: ZoneId, evidence: LocationEvidence?): Boolean =
        locationMayTrigger(reminder, now, zone) && withinRadius(now, reminder.radiusMeters, evidence)

    fun evaluate(
        window: TimeWindow,
        nowMillis: Long,
        enabled: Boolean,
        notified: Boolean,
        completed: Boolean,
        radiusMeters: Int,
        evidence: LocationEvidence?,
    ): Boolean {
        if (!enabled || notified || completed || nowMillis !in window || radiusMeters <= 0) {
            return false
        }

        return withinRadius(nowMillis, radiusMeters, evidence)
    }

    private fun withinRadius(nowMillis: Long, radiusMeters: Int, evidence: LocationEvidence?): Boolean {
        if (radiusMeters <= 0) return false
        val location = evidence ?: return false
        val ageMillis = nowMillis - location.observedAtMillis
        return location.observedAtMillis <= nowMillis &&
            ageMillis in 0..MAX_LOCATION_AGE_MILLIS &&
            location.distanceMeters in 0.0..radiusMeters.toDouble()
    }
}
