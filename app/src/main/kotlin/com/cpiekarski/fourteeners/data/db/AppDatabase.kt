package com.cpiekarski.fourteeners.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SummitEntity::class,
        WeatherForecastEntity::class,
        WeatherAlertEntity::class,
        LightningStrikeEntity::class,
        RadarFrameEntity::class,
        WeatherWatchEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun summitDao(): SummitDao
    abstract fun weatherDao(): WeatherDao

    companion object {
        const val NAME = "summit_register"

        /**
         * Version 1 databases were created by SQLiteOpenHelper with this same table.
         * Room only needs to record its own identity after that.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) = Unit
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weather_forecast (
                        peakName TEXT NOT NULL,
                        product TEXT NOT NULL,
                        payload TEXT NOT NULL,
                        source TEXT NOT NULL,
                        fetchedAt INTEGER NOT NULL,
                        PRIMARY KEY(peakName, product)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weather_alert (
                        alertId TEXT NOT NULL,
                        peakName TEXT NOT NULL,
                        event TEXT NOT NULL,
                        headline TEXT NOT NULL,
                        fetchedAt INTEGER NOT NULL,
                        PRIMARY KEY(alertId, peakName)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS lightning_strike (
                        flashId TEXT NOT NULL PRIMARY KEY,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        strikeTime INTEGER NOT NULL,
                        energy REAL,
                        rangeName TEXT NOT NULL,
                        seenAt INTEGER NOT NULL,
                        notified INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS radar_frame (
                        rangeName TEXT NOT NULL,
                        frameTime INTEGER NOT NULL,
                        filePath TEXT NOT NULL,
                        PRIMARY KEY(rangeName, frameTime)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weather_watch (
                        rangeName TEXT NOT NULL PRIMARY KEY,
                        radiusKm REAL NOT NULL,
                        armedUntil INTEGER NOT NULL,
                        enabled INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
        }
    }
}
