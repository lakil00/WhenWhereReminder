package com.example.whenwherereminder.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.TypeConverters
import java.time.LocalDate
import java.time.LocalTime

@Database(entities = [ReminderRow::class, LocationRow::class], version = 2, exportSchema = false)
@TypeConverters(ReminderTimeConverters::class)
internal abstract class ReminderDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao
    abstract fun locations(): LocationDao
}

internal class ReminderTimeConverters {
    @TypeConverter
    fun dateToEpochDay(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun epochDayToDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun timeToNanoOfDay(value: LocalTime?): Long? = value?.toNanoOfDay()

    @TypeConverter
    fun nanoOfDayToTime(value: Long?): LocalTime? = value?.let(LocalTime::ofNanoOfDay)
}

internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE reminders_new (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                title TEXT NOT NULL, description TEXT NOT NULL,
                date INTEGER, startTime INTEGER, endTime INTEGER,
                locationId INTEGER, locationName TEXT, latitude REAL, longitude REAL,
                radiusMeters INTEGER NOT NULL, enabled INTEGER NOT NULL,
                notified INTEGER NOT NULL, completed INTEGER NOT NULL, revision INTEGER NOT NULL,
                mode TEXT NOT NULL DEFAULT 'AND',
                FOREIGN KEY(locationId) REFERENCES locations(id) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO reminders_new (
                id, title, description, date, startTime, endTime, locationId, locationName,
                latitude, longitude, radiusMeters, enabled, notified, completed, revision
            )
            SELECT id, title, description, date, startTime, endTime, locationId, locationName,
                latitude, longitude, radiusMeters, enabled, notified, completed, revision
            FROM reminders
            """.trimIndent(),
        )
        db.execSQL("DROP TABLE reminders")
        db.execSQL("ALTER TABLE reminders_new RENAME TO reminders")
        db.execSQL("CREATE INDEX index_reminders_locationId ON reminders (locationId)")
    }
}
