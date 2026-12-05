package com.example.whenwherereminder.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.LocalDate
import java.time.LocalTime

@Database(entities = [ReminderRow::class, LocationRow::class], version = 1, exportSchema = false)
@TypeConverters(ReminderTimeConverters::class)
internal abstract class ReminderDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao
    abstract fun locations(): LocationDao
}

internal class ReminderTimeConverters {
    @TypeConverter
    fun dateToEpochDay(value: LocalDate): Long = value.toEpochDay()

    @TypeConverter
    fun epochDayToDate(value: Long): LocalDate = LocalDate.ofEpochDay(value)

    @TypeConverter
    fun timeToNanoOfDay(value: LocalTime): Long = value.toNanoOfDay()

    @TypeConverter
    fun nanoOfDayToTime(value: Long): LocalTime = LocalTime.ofNanoOfDay(value)
}
