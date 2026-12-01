package com.cpiekarski.fourteeners.data.weather

import org.json.JSONObject
import java.time.OffsetDateTime
import java.util.Locale

object WeatherParsers {
    private val speed = Regex("""(\d+)""")

    fun hourlyUrl(pointsJson: String): String? {
        return JSONObject(pointsJson).optJSONObject("properties")?.optString("forecastHourly")?.ifBlank { null }
    }

    fun dailyUrl(pointsJson: String): String? {
        return JSONObject(pointsJson).optJSONObject("properties")?.optString("forecast")?.ifBlank { null }
    }

    fun nwsHours(hourlyJson: String): List<HourSlot> {
        val periods = JSONObject(hourlyJson).optJSONObject("properties")?.optJSONArray("periods") ?: return emptyList()
        val slots = mutableListOf<HourSlot>()
        for (index in 0 until periods.length()) {
            val period = periods.getJSONObject(index)
            val start = period.optString("startTime")
            val time = runCatching { OffsetDateTime.parse(start).toInstant().toEpochMilli() }.getOrNull() ?: continue
            val precip = period.optJSONObject("probabilityOfPrecipitation")?.let { value ->
                if (value.isNull("value")) null else value.optInt("value")
            }
            slots += HourSlot(
                timeMillis = time,
                tempF = if (period.has("temperature") && !period.isNull("temperature")) period.getInt("temperature") else null,
                windMph = mph(period.optString("windSpeed")),
                gustMph = mph(period.optString("windGust")),
                precipPercent = precip,
                sky = period.optString("shortForecast").ifBlank { null }
            )
        }
        return slots
    }

    fun nwsDates(forecastJson: String): Set<String> {
        val periods = JSONObject(forecastJson).optJSONObject("properties")?.optJSONArray("periods") ?: return emptySet()
        val dates = mutableSetOf<String>()
        for (index in 0 until periods.length()) {
            val start = periods.getJSONObject(index).optString("startTime")
            val date = runCatching { OffsetDateTime.parse(start).toLocalDate().toString() }.getOrNull()
            if (date != null) dates += date
        }
        return dates
    }

    fun openMeteoDays(json: String, nwsDates: Set<String>): List<DaySlot> {
        val daily = JSONObject(json).optJSONObject("daily") ?: return emptyList()
        val dates = daily.optJSONArray("time") ?: return emptyList()
        val highs = daily.optJSONArray("temperature_2m_max")
        val lows = daily.optJSONArray("temperature_2m_min")
        val winds = daily.optJSONArray("wind_speed_10m_max")
        val gusts = daily.optJSONArray("wind_gusts_10m_max")
        val precip = daily.optJSONArray("precipitation_probability_max")
        val days = mutableListOf<DaySlot>()
        for (index in 0 until dates.length()) {
            val date = dates.optString(index)
            if (date.isBlank()) continue
            val wind = number(winds, index)?.toInt()
            val gust = number(gusts, index)?.toInt()
            days += DaySlot(
                date = date,
                highF = number(highs, index)?.toInt(),
                lowF = number(lows, index)?.toInt(),
                windMph = gust ?: wind,
                precipPercent = number(precip, index)?.toInt(),
                fromNws = date in nwsDates
            )
        }
        return days
    }

    fun lightning(json: String): List<Strike> {
        val features = JSONObject(json).optJSONArray("features") ?: return emptyList()
        val strikes = mutableListOf<Strike>()
        for (index in 0 until features.length()) {
            val feature = features.optJSONObject(index) ?: continue
            val coords = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
            if (coords.length() < 2) continue
            val lon = coords.optDouble(0)
            val lat = coords.optDouble(1)
            val props = feature.optJSONObject("properties") ?: JSONObject()
            val time = strikeTime(props) ?: continue
            val id = props.optString("id").ifBlank { props.optString("flash_id") }
                .ifBlank { "${lat.round4()}:${lon.round4()}:$time" }
            val energy = when {
                props.has("energy") && !props.isNull("energy") -> props.optDouble("energy")
                props.has("energy_fj") && !props.isNull("energy_fj") -> props.optDouble("energy_fj")
                else -> null
            }
            strikes += Strike(id, lat, lon, time, energy)
        }
        return strikes
    }

    fun alerts(json: String): List<WeatherAlert> {
        val features = JSONObject(json).optJSONArray("features") ?: return emptyList()
        val alerts = mutableListOf<WeatherAlert>()
        for (index in 0 until features.length()) {
            val feature = features.optJSONObject(index) ?: continue
            val props = feature.optJSONObject("properties") ?: continue
            val id = feature.optString("id").ifBlank { props.optString("id") }
            val event = props.optString("event")
            if (id.isBlank() || event.isBlank()) continue
            alerts += WeatherAlert(id, event, props.optString("headline"))
        }
        return alerts
    }

    fun radarFrames(json: String): RadarCatalog? {
        val root = JSONObject(json)
        val host = root.optString("host").ifBlank { return null }
        val past = root.optJSONObject("radar")?.optJSONArray("past") ?: return RadarCatalog(host, emptyList())
        val frames = mutableListOf<Pair<Long, String>>()
        for (index in 0 until past.length()) {
            val frame = past.optJSONObject(index) ?: continue
            val time = frame.optLong("time")
            val path = frame.optString("path")
            if (time > 0 && path.isNotBlank()) frames += time * 1000L to path
        }
        return RadarCatalog(host, frames.takeLast(6))
    }

    fun radarImageUrl(host: String, path: String, latitude: Double, longitude: Double): String {
        val lat = String.format(Locale.US, "%.4f", latitude)
        val lon = String.format(Locale.US, "%.4f", longitude)
        return "$host$path/512/6/$lat/$lon/2/1_0.png"
    }

    private fun mph(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        return speed.find(text)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun number(array: org.json.JSONArray?, index: Int): Double? {
        if (array == null || index >= array.length() || array.isNull(index)) return null
        return array.optDouble(index)
    }

    private fun strikeTime(props: JSONObject): Long? {
        val named = listOf("flash_time", "time", "utc").firstNotNullOfOrNull { key ->
            props.optString(key).ifBlank { null }
        } ?: ""
        if (named.isNotBlank()) {
            val parsed = runCatching { OffsetDateTime.parse(named).toInstant().toEpochMilli() }.getOrNull()
            if (parsed != null) return parsed
            named.toLongOrNull()?.let { raw ->
                return if (raw < 10_000_000_000L) raw * 1000L else raw
            }
        }
        if (props.has("age_seconds") && !props.isNull("age_seconds")) {
            return System.currentTimeMillis() - props.optLong("age_seconds") * 1000L
        }
        return null
    }

    private fun Double.round4(): String = String.format(Locale.US, "%.4f", this)
}

data class RadarCatalog(
    val host: String,
    val frames: List<Pair<Long, String>>
)
