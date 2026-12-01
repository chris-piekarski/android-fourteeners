package com.cpiekarski.fourteeners.data.weather

import android.location.Location
import com.cpiekarski.fourteeners.data.PeakCatalog
import com.cpiekarski.fourteeners.utils.SRLOG
import java.io.File
import java.util.Locale

data class SyncOutcome(
    val steps: List<String> = emptyList(),
    val newStrikes: List<Strike> = emptyList(),
    val newAlerts: List<Pair<String, WeatherAlert>> = emptyList(),
    val changes: List<ForecastChange> = emptyList()
)

class WeatherSync(
    private val catalog: PeakCatalog,
    private val repository: WeatherRepository,
    private val client: WeatherClient,
    private val radarDir: File,
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend fun sync(
        fix: Location?,
        onScreenRange: String?,
        watchedRange: String?,
        onRangeDone: suspend (String) -> Unit = {}
    ): SyncOutcome {
        if (!client.online()) return SyncOutcome()
        val now = clock()
        repository.deleteExpired(now)
        val current = currentRange(fix, onScreenRange, watchedRange)
        val order = syncRangeOrder(current, catalog.ranges())
        val steps = mutableListOf<String>()
        val newStrikes = mutableListOf<Strike>()
        val newAlerts = mutableListOf<Pair<String, WeatherAlert>>()
        val changes = mutableListOf<ForecastChange>()
        val knownStrikes = repository.strikeIds().toMutableSet()
        order.forEachIndexed { index, range ->
            val priority = index == 0
            if (priority) {
                steps += "lightning:$range"
                newStrikes += fetchLightning(range, knownStrikes, now)
                steps += "radar:$range"
                fetchRadar(range)
            }
            catalog.peaksInRange(range).forEach { peak ->
                steps += "hourly:$range"
                changes += fetchHourly(peak.getName(), now)
                steps += "daily:$range"
                fetchDaily(peak.getName(), peak.getLatitude(), peak.getLongitude(), peak.getElevation(), now)
                steps += "alerts:$range"
                newAlerts += fetchAlerts(peak.getName(), peak.getLatitude(), peak.getLongitude(), now)
            }
            onRangeDone(range)
        }
        return SyncOutcome(steps, newStrikes, newAlerts, changes)
    }

    fun currentRange(fix: Location?, onScreenRange: String?, watchedRange: String?): String? {
        if (fix != null) {
            return catalog.nearest(fix, 1).firstOrNull()?.getRange()
        }
        if (!onScreenRange.isNullOrBlank() && catalog.namesInRange(onScreenRange) != null) return onScreenRange
        if (!watchedRange.isNullOrBlank() && catalog.namesInRange(watchedRange) != null) return watchedRange
        return catalog.ranges().firstOrNull()
    }

    private suspend fun fetchLightning(range: String, known: MutableSet<String>, now: Long): List<Strike> {
        val box = catalog.rangeBox(range) ?: return emptyList()
        val url = String.format(
            Locale.US,
            "%s?bbox=%.4f,%.4f,%.4f,%.4f",
            LIGHTNING_URL,
            box.west,
            box.south,
            box.east,
            box.north
        )
        val body = client.text(url) ?: return emptyList()
        val strikes = runCatching { WeatherParsers.lightning(body) }.getOrElse {
            SRLOG.w(TAG, "lightning parse: $it")
            emptyList()
        }
        val fresh = strikes.filter { it.id !in known }
        repository.addStrikes(range, fresh, now)
        known += fresh.map { it.id }
        return fresh
    }

    private suspend fun fetchRadar(range: String) {
        val box = catalog.rangeBox(range) ?: return
        val body = client.text(RADAR_URL) ?: return
        val catalogFrames = runCatching { WeatherParsers.radarFrames(body) }.getOrNull() ?: return
        val saved = mutableListOf<RadarFrame>()
        catalogFrames.frames.forEach { (time, path) ->
            val url = WeatherParsers.radarImageUrl(catalogFrames.host, path, box.centerLat, box.centerLon)
            val bytes = client.bytes(url) ?: return@forEach
            if (bytes.isEmpty()) return@forEach
            val file = File(radarDir, "${range.replace(' ', '_')}-$time.png")
            radarDir.mkdirs()
            file.writeBytes(bytes)
            saved += RadarFrame(time, file.absolutePath)
        }
        repository.saveRadar(range, saved)
    }

    private suspend fun fetchHourly(name: String, now: Long): List<ForecastChange> {
        val fetched = repository.hourlyFetchedAt(name)
        if (fetched != null && now - fetched < HOURLY_REFRESH_MS) return emptyList()
        val peak = catalog.peak(name) ?: return emptyList()
        val previous = repository.hourly(name)
        val points = client.text(pointUrl(peak.getLatitude(), peak.getLongitude())) ?: return emptyList()
        val hourlyUrl = runCatching { WeatherParsers.hourlyUrl(points) }.getOrNull() ?: return emptyList()
        val body = client.text(hourlyUrl) ?: return emptyList()
        val slots = runCatching { WeatherParsers.nwsHours(body) }.getOrDefault(emptyList())
        if (slots.isEmpty()) return emptyList()
        repository.saveHourly(name, slots, now)
        return WeatherRules.changes(previous, slots, java.time.ZoneId.systemDefault()).map { reason ->
            ForecastChange(name, reason)
        }
    }

    private suspend fun fetchDaily(name: String, latitude: Double, longitude: Double, elevationFeet: Int, now: Long) {
        val fetched = repository.dailyFetchedAt(name)
        if (fetched != null && now - fetched < DAILY_REFRESH_MS) return
        val points = client.text(pointUrl(latitude, longitude))
        val nwsDates = if (points == null) {
            emptySet()
        } else {
            val dailyUrl = runCatching { WeatherParsers.dailyUrl(points) }.getOrNull()
            val body = dailyUrl?.let { client.text(it) }
            if (body == null) emptySet() else runCatching { WeatherParsers.nwsDates(body) }.getOrDefault(emptySet())
        }
        val elevationMeters = (elevationFeet * 0.3048).toInt()
        val meteo = client.text(meteoUrl(latitude, longitude, elevationMeters)) ?: return
        val days = runCatching { WeatherParsers.openMeteoDays(meteo, nwsDates) }.getOrDefault(emptyList())
        repository.saveDaily(name, days, now)
    }

    private suspend fun fetchAlerts(name: String, latitude: Double, longitude: Double, now: Long): List<Pair<String, WeatherAlert>> {
        val body = client.text(alertUrl(latitude, longitude)) ?: return emptyList()
        val alerts = runCatching { WeatherParsers.alerts(body) }.getOrDefault(emptyList())
        val known = repository.knownAlertIds(name)
        val fresh = alerts.filter { it.id !in known }
        repository.addAlerts(name, alerts, now)
        return fresh.map { name to it }
    }

    private fun pointUrl(latitude: Double, longitude: Double): String {
        return String.format(Locale.US, "https://api.weather.gov/points/%.4f,%.4f", latitude, longitude)
    }

    private fun alertUrl(latitude: Double, longitude: Double): String {
        return String.format(Locale.US, "https://api.weather.gov/alerts/active?point=%.4f,%.4f", latitude, longitude)
    }

    private fun meteoUrl(latitude: Double, longitude: Double, elevationMeters: Int): String {
        return String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&elevation=%d" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max" +
                "&temperature_unit=fahrenheit&wind_speed_unit=mph&forecast_days=10&timezone=auto",
            latitude,
            longitude,
            elevationMeters
        )
    }

    companion object {
        private const val TAG = "WeatherSync"
        private const val LIGHTNING_URL = "https://api.librewxr.net/v2/lightning"
        private const val RADAR_URL = "https://api.librewxr.net/public/weather-maps.json"
        private const val HOURLY_REFRESH_MS = 30L * 60L * 1000L
        private const val DAILY_REFRESH_MS = 3L * 60L * 60L * 1000L
    }
}
