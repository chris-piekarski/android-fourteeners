package com.cpiekarski.fourteeners.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface WeatherDao {
    @Query("SELECT * FROM weather_forecast WHERE peakName = :peak AND product = :product")
    suspend fun forecast(peak: String, product: String): WeatherForecastEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertForecast(row: WeatherForecastEntity)

    @Query("SELECT * FROM weather_alert WHERE peakName = :peak")
    suspend fun alerts(peak: String): List<WeatherAlertEntity>

    @Query("SELECT alertId FROM weather_alert WHERE peakName = :peak")
    suspend fun alertIds(peak: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlerts(rows: List<WeatherAlertEntity>)

    @Query("SELECT flashId FROM lightning_strike")
    suspend fun strikeIds(): List<String>

    @Query("SELECT notified FROM lightning_strike WHERE flashId = :id")
    suspend fun strikeNotified(id: String): Boolean?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStrikes(rows: List<LightningStrikeEntity>)

    @Query("UPDATE lightning_strike SET notified = 1 WHERE flashId = :id")
    suspend fun markNotified(id: String)

    @Query("SELECT * FROM lightning_strike WHERE rangeName = :range AND strikeTime >= :cutoff ORDER BY strikeTime DESC")
    suspend fun strikes(range: String, cutoff: Long): List<LightningStrikeEntity>

    @Query("SELECT MAX(seenAt) FROM lightning_strike WHERE rangeName = :range")
    suspend fun strikesSeenAt(range: String): Long?

    @Query("DELETE FROM lightning_strike WHERE strikeTime < :cutoff")
    suspend fun deleteOldStrikes(cutoff: Long)

    @Query("SELECT * FROM radar_frame WHERE rangeName = :range ORDER BY frameTime ASC")
    suspend fun radar(range: String): List<RadarFrameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRadar(rows: List<RadarFrameEntity>)

    @Query("DELETE FROM radar_frame WHERE frameTime < :cutoff")
    suspend fun deleteOldRadar(cutoff: Long)

    @Query("SELECT * FROM weather_watch WHERE rangeName = :range")
    suspend fun watch(range: String): WeatherWatchEntity?

    @Query("SELECT * FROM weather_watch WHERE enabled = 1 ORDER BY armedUntil DESC LIMIT 1")
    suspend fun activeWatch(): WeatherWatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatch(row: WeatherWatchEntity)

    @Query("SELECT MAX(fetchedAt) FROM weather_forecast")
    suspend fun newestForecastAt(): Long?
}
