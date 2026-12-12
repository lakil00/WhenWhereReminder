package com.example.whenwherereminder.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.whenwherereminder.domain.model.Reminder
import com.example.whenwherereminder.domain.model.ReminderMode
import com.example.whenwherereminder.domain.model.SavedLocation
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = LocationRow::class,
            parentColumns = ["id"],
            childColumns = ["locationId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("locationId")],
)
internal data class ReminderRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val title: String,
    val description: String,
    val date: LocalDate?,
    val startTime: LocalTime?,
    val endTime: LocalTime?,
    val locationId: Long?,
    val locationName: String?,
    val latitude: Double?,
    val longitude: Double?,
    val radiusMeters: Int,
    val enabled: Boolean,
    val notified: Boolean,
    val completed: Boolean,
    val revision: Long,
    @ColumnInfo(defaultValue = "'AND'") val mode: String,
) {
    fun toReminder() = Reminder(
        id = id,
        title = title,
        description = description,
        date = date,
        startTime = startTime,
        endTime = endTime,
        locationId = locationId,
        locationName = locationName,
        latitude = latitude,
        longitude = longitude,
        radiusMeters = radiusMeters,
        enabled = enabled,
        notified = notified,
        completed = completed,
        revision = revision,
        mode = ReminderMode.valueOf(mode),
    )
}

internal fun Reminder.toRow() = ReminderRow(
    id = id,
    title = title,
    description = description,
    date = date,
    startTime = startTime,
    endTime = endTime,
    locationId = locationId,
    locationName = locationName,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    enabled = enabled,
    notified = notified,
    completed = completed,
    revision = revision,
    mode = mode.name,
)

@Entity(tableName = "locations")
internal data class LocationRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
) {
    fun toSavedLocation() = SavedLocation(id, name, latitude, longitude, radiusMeters)
}

internal fun SavedLocation.toRow() = LocationRow(id, name, latitude, longitude, radiusMeters)
