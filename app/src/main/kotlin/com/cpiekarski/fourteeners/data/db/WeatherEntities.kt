package com.cpiekarski.fourteeners.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "weather_forecast", primaryKeys = ["peakName", "product"])
data class WeatherForecastEntity(
    val peakName: String,
    val product: String,
    val payload: String,
    val source: String,
    val fetchedAt: Long
)

@Entity(tableName = "weather_alert", primaryKeys = ["alertId", "peakName"])
data class WeatherAlertEntity(
    val alertId: String,
    val peakName: String,
    val event: String,
    val headline: String,
    val fetchedAt: Long
)

@Entity(tableName = "lightning_strike")
data class LightningStrikeEntity(
    @PrimaryKey val flashId: String,
    val latitude: Double,
    val longitude: Double,
    val strikeTime: Long,
    val energy: Double?,
    val rangeName: String,
    val seenAt: Long,
    val notified: Boolean
)

@Entity(tableName = "radar_frame", primaryKeys = ["rangeName", "frameTime"])
data class RadarFrameEntity(
    val rangeName: String,
    val frameTime: Long,
    val filePath: String
)

@Entity(tableName = "weather_watch")
data class WeatherWatchEntity(
    @PrimaryKey val rangeName: String,
    val radiusKm: Double,
    val armedUntil: Long,
    val enabled: Boolean
)
