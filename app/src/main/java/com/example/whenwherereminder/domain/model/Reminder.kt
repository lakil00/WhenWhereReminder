package com.example.whenwherereminder.domain.model

import java.time.LocalDate
import java.time.LocalTime

data class Reminder(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val locationId: Long,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int = 250,
    val enabled: Boolean = true,
    val notified: Boolean = false,
    val completed: Boolean = false,
    val revision: Long = 1,
)
