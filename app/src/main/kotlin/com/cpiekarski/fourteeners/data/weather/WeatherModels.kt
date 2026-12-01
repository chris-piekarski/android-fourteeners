package com.cpiekarski.fourteeners.data.weather

data class HourSlot(
    val timeMillis: Long,
    val tempF: Int?,
    val windMph: Int?,
    val gustMph: Int?,
    val precipPercent: Int?,
    val sky: String?
)

data class DaySlot(
    val date: String,
    val highF: Int?,
    val lowF: Int?,
    val windMph: Int?,
    val precipPercent: Int?,
    val fromNws: Boolean
)

data class Strike(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val timeMillis: Long,
    val energy: Double?
)

data class WeatherAlert(
    val id: String,
    val event: String,
    val headline: String
)

data class RadarFrame(
    val timeMillis: Long,
    val filePath: String
)

data class ForecastChange(
    val peakName: String,
    val reason: String
)

sealed class HikeWeather {
    data class Turnaround(val timeMillis: Long) : HikeWeather()
    data class StrikeNearby(val kilometers: Int, val ageMinutes: Int) : HikeWeather()
    data object None : HikeWeather()
}

data class PeakSnapshot(
    val name: String,
    val range: String,
    val elevationFeet: Int,
    val latitude: Double,
    val longitude: Double,
    val hourly: List<HourSlot> = emptyList(),
    val hourlyAt: Long? = null,
    val daily: List<DaySlot> = emptyList(),
    val dailyAt: Long? = null,
    val strikes: List<Strike> = emptyList(),
    val strikesAt: Long? = null,
    val radar: List<RadarFrame> = emptyList(),
    val alerts: List<WeatherAlert> = emptyList()
)

data class WatchState(
    val rangeName: String,
    val enabled: Boolean,
    val armedUntil: Long
)
