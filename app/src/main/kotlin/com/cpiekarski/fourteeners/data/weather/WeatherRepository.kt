package com.cpiekarski.fourteeners.data.weather

import com.cpiekarski.fourteeners.data.PeakCatalog
import com.cpiekarski.fourteeners.data.db.LightningStrikeEntity
import com.cpiekarski.fourteeners.data.db.RadarFrameEntity
import com.cpiekarski.fourteeners.data.db.WeatherAlertEntity
import com.cpiekarski.fourteeners.data.db.WeatherDao
import com.cpiekarski.fourteeners.data.db.WeatherForecastEntity
import com.cpiekarski.fourteeners.data.db.WeatherWatchEntity

class WeatherRepository(
    private val dao: WeatherDao,
    private val catalog: PeakCatalog
) {
    suspend fun rangeSnapshot(range: String, now: Long): List<PeakSnapshot> {
        return catalog.peaksInRange(range).mapNotNull { peak -> loadPeak(peak.getName(), now) }
    }

    suspend fun peakSnapshot(name: String, now: Long): PeakSnapshot? = loadPeak(name, now)

    suspend fun hikeWeather(name: String, now: Long): HikeWeather {
        val peak = catalog.peak(name) ?: return HikeWeather.None
        val snap = loadPeak(name, now) ?: return HikeWeather.None
        return WeatherRules.hikeLine(
            snap.hourly,
            snap.hourlyAt,
            snap.strikes,
            snap.strikesAt,
            peak.getLatitude(),
            peak.getLongitude(),
            now
        )
    }

    suspend fun hourly(name: String): List<HourSlot> {
        val row = dao.forecast(name, HOURLY) ?: return emptyList()
        return runCatching { WeatherCodec.hourly(row.payload) }.getOrDefault(emptyList())
    }

    suspend fun hourlyFetchedAt(name: String): Long? = dao.forecast(name, HOURLY)?.fetchedAt

    suspend fun dailyFetchedAt(name: String): Long? = dao.forecast(name, DAILY)?.fetchedAt

    suspend fun saveHourly(name: String, slots: List<HourSlot>, fetchedAt: Long) {
        if (slots.isEmpty()) return
        dao.upsertForecast(
            WeatherForecastEntity(name, HOURLY, WeatherCodec.hourlyJson(slots), "nws", fetchedAt)
        )
    }

    suspend fun saveDaily(name: String, days: List<DaySlot>, fetchedAt: Long) {
        if (days.isEmpty()) return
        dao.upsertForecast(
            WeatherForecastEntity(name, DAILY, WeatherCodec.dailyJson(days), "open-meteo", fetchedAt)
        )
    }

    suspend fun strikeIds(): Set<String> = dao.strikeIds().toSet()

    suspend fun addStrikes(range: String, strikes: List<Strike>, seenAt: Long) {
        if (strikes.isEmpty()) return
        dao.insertStrikes(
            strikes.map { strike ->
                LightningStrikeEntity(
                    flashId = strike.id,
                    latitude = strike.latitude,
                    longitude = strike.longitude,
                    strikeTime = strike.timeMillis,
                    energy = strike.energy,
                    rangeName = range,
                    seenAt = seenAt,
                    notified = false
                )
            }
        )
    }

    suspend fun notified(id: String): Boolean = dao.strikeNotified(id) == true

    suspend fun markNotified(id: String) = dao.markNotified(id)

    suspend fun knownAlertIds(peak: String): Set<String> = dao.alertIds(peak).toSet()

    suspend fun addAlerts(peak: String, alerts: List<WeatherAlert>, fetchedAt: Long) {
        if (alerts.isEmpty()) return
        dao.upsertAlerts(
            alerts.map { alert ->
                WeatherAlertEntity(alert.id, peak, alert.event, alert.headline, fetchedAt)
            }
        )
    }

    suspend fun saveRadar(range: String, frames: List<RadarFrame>) {
        if (frames.isEmpty()) return
        dao.upsertRadar(frames.map { RadarFrameEntity(range, it.timeMillis, it.filePath) })
    }

    suspend fun watch(range: String): WatchState? {
        val row = dao.watch(range) ?: return null
        return WatchState(row.rangeName, row.enabled, row.armedUntil)
    }

    suspend fun activeWatch(now: Long): WatchState? {
        val row = dao.activeWatch() ?: return null
        if (!row.enabled || row.armedUntil <= now) return null
        return WatchState(row.rangeName, true, row.armedUntil)
    }

    suspend fun setWatch(range: String, enabled: Boolean, armedUntil: Long, radiusKm: Double) {
        dao.upsertWatch(WeatherWatchEntity(range, radiusKm, armedUntil, enabled))
    }

    suspend fun newestForecastAt(): Long? = dao.newestForecastAt()

    suspend fun deleteExpired(now: Long) {
        dao.deleteOldStrikes(now - STRIKE_KEEP_MS)
        dao.deleteOldRadar(now - RADAR_KEEP_MS)
    }

    private suspend fun loadPeak(name: String, now: Long): PeakSnapshot? {
        val peak = catalog.peak(name) ?: return null
        val hourlyRow = dao.forecast(name, HOURLY)
        val dailyRow = dao.forecast(name, DAILY)
        val strikes = dao.strikes(peak.getRange(), now - STRIKE_KEEP_MS).map { row ->
            Strike(row.flashId, row.latitude, row.longitude, row.strikeTime, row.energy)
        }
        return PeakSnapshot(
            name = peak.getName(),
            range = peak.getRange(),
            elevationFeet = peak.getElevation(),
            latitude = peak.getLatitude(),
            longitude = peak.getLongitude(),
            hourly = hourlyRow?.let { runCatching { WeatherCodec.hourly(it.payload) }.getOrDefault(emptyList()) }.orEmpty(),
            hourlyAt = hourlyRow?.fetchedAt,
            daily = dailyRow?.let { runCatching { WeatherCodec.daily(it.payload) }.getOrDefault(emptyList()) }.orEmpty(),
            dailyAt = dailyRow?.fetchedAt,
            strikes = strikes,
            strikesAt = dao.strikesSeenAt(peak.getRange()),
            radar = dao.radar(peak.getRange()).map { RadarFrame(it.frameTime, it.filePath) },
            alerts = dao.alerts(name).map { WeatherAlert(it.alertId, it.event, it.headline) }
        )
    }

    companion object {
        const val HOURLY = "hourly"
        const val DAILY = "daily"
        private const val STRIKE_KEEP_MS = 6L * 60L * 60L * 1000L
        private const val RADAR_KEEP_MS = 3L * 60L * 60L * 1000L
    }
}
