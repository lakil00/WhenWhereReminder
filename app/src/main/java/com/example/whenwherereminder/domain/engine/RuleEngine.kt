package com.example.whenwherereminder.domain.engine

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

        val location = evidence ?: return false
        val ageMillis = nowMillis - location.observedAtMillis
        return location.observedAtMillis <= nowMillis &&
            ageMillis in 0..MAX_LOCATION_AGE_MILLIS &&
            location.distanceMeters in 0.0..radiusMeters.toDouble()
    }
}
