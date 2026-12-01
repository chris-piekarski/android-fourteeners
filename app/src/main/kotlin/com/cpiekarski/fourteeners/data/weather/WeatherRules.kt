package com.cpiekarski.fourteeners.data.weather

import com.cpiekarski.fourteeners.utils.Mountain
import java.time.Instant
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object WeatherRules {
    const val STORM_PRECIP_PERCENT = 40
    const val GUST_GATE_MPH = 40
    const val LIGHTNING_STALE_MS = 30L * 60L * 1000L
    const val HOURLY_STALE_MS = 6L * 60L * 60L * 1000L
    const val STRIKE_SUMMIT_KM = 30.0
    const val STRIKE_PHONE_KM = 20.0
    const val STRIKE_CLOSE_KM = 15.0
    const val LIGHTNING_QUIET_MS = 10L * 60L * 1000L
    private const val HIKE_START_HOUR = 5
    private const val HIKE_END_HOUR = 16

    fun turnaround(slots: List<HourSlot>): Long? {
        return slots.firstOrNull { (it.precipPercent ?: 0) >= STORM_PRECIP_PERCENT }?.timeMillis
    }

    fun strongestGust(slots: List<HourSlot>, zone: ZoneId): Int? {
        return hikeHours(slots, zone).mapNotNull { it.gustMph ?: it.windMph }.maxOrNull()
    }

    fun hourlyStale(fetchedAt: Long?, now: Long): Boolean {
        return fetchedAt != null && now - fetchedAt > HOURLY_STALE_MS
    }

    fun lightningStale(fetchedAt: Long?, now: Long): Boolean {
        return fetchedAt != null && now - fetchedAt > LIGHTNING_STALE_MS
    }

    fun changes(previous: List<HourSlot>, next: List<HourSlot>, zone: ZoneId): List<String> {
        val reasons = mutableListOf<String>()
        val oldTurn = turnaround(previous)
        val newTurn = turnaround(next)
        if (oldTurn != null && newTurn != null && oldTurn - newTurn >= 60L * 60L * 1000L) {
            reasons += "turnaround"
        }
        val oldGust = strongestGust(previous, zone)
        val newGust = strongestGust(next, zone)
        if (oldGust != null && newGust != null && (oldGust >= GUST_GATE_MPH) != (newGust >= GUST_GATE_MPH)) {
            reasons += "gust"
        }
        return reasons
    }

    fun hikeLine(hourly: List<HourSlot>, hourlyAt: Long?, strikes: List<Strike>, strikesAt: Long?, summitLat: Double, summitLon: Double, now: Long): HikeWeather {
        val nearest = strikes.minByOrNull { distanceKm(summitLat, summitLon, it.latitude, it.longitude) }
        if (nearest != null && !lightningStale(strikesAt, now)) {
            val km = distanceKm(summitLat, summitLon, nearest.latitude, nearest.longitude)
            if (km <= STRIKE_SUMMIT_KM) {
                val age = ((now - nearest.timeMillis) / 60000L).toInt().coerceAtLeast(0)
                return HikeWeather.StrikeNearby(km.toInt(), age)
            }
        }
        val turn = turnaround(hourly)
        return if (turn != null && hourlyAt != null) HikeWeather.Turnaround(turn) else HikeWeather.None
    }

    fun chooseStrikes(
        strikes: List<Strike>,
        peaks: List<Mountain>,
        phoneLat: Double?,
        phoneLon: Double?,
        lastNoticeAt: Long?,
        now: Long,
        notifiedIds: Set<String>
    ): List<Strike> {
        var last = lastNoticeAt
        val chosen = mutableListOf<Strike>()
        val ordered = strikes.sortedBy { strike ->
            peaks.minOfOrNull { peak ->
                distanceKm(peak.getLatitude(), peak.getLongitude(), strike.latitude, strike.longitude)
            } ?: Double.MAX_VALUE
        }
        ordered.forEach { strike ->
            val summitKm = peaks.minOfOrNull { peak ->
                distanceKm(peak.getLatitude(), peak.getLongitude(), strike.latitude, strike.longitude)
            }
            val phoneKm = if (phoneLat != null && phoneLon != null) {
                distanceKm(phoneLat, phoneLon, strike.latitude, strike.longitude)
            } else {
                null
            }
            if (allowLightningNotice(summitKm, phoneKm, strike.id in notifiedIds, last, now)) {
                chosen += strike
                last = now
            }
        }
        return chosen
    }

    fun allowLightningNotice(
        distanceToSummitKm: Double?,
        distanceToPhoneKm: Double?,
        alreadyNotified: Boolean,
        lastNoticeAt: Long?,
        now: Long
    ): Boolean {
        if (alreadyNotified) return false
        val summitHit = distanceToSummitKm != null && distanceToSummitKm <= STRIKE_SUMMIT_KM
        val phoneHit = distanceToPhoneKm != null && distanceToPhoneKm <= STRIKE_PHONE_KM
        if (!summitHit && !phoneHit) return false
        val close = (distanceToSummitKm != null && distanceToSummitKm <= STRIKE_CLOSE_KM) ||
            (distanceToPhoneKm != null && distanceToPhoneKm <= STRIKE_CLOSE_KM)
        if (close) return true
        return lastNoticeAt == null || now - lastNoticeAt >= LIGHTNING_QUIET_MS
    }

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earth = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * earth * asin(sqrt(a))
    }

    fun tileSky(sky: String?): String {
        if (sky.isNullOrBlank()) return ""
        var text: String = sky
        listOf("Slight Chance ", "Chance ", "Patchy ", "Areas Of ", "Areas of ").forEach { prefix ->
            if (text.startsWith(prefix)) text = text.removePrefix(prefix)
        }
        return text
    }

    fun endOfLocalDay(now: Long, zone: ZoneId): Long {
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private fun hikeHours(slots: List<HourSlot>, zone: ZoneId): List<HourSlot> {
        return slots.filter { slot ->
            val hour = Instant.ofEpochMilli(slot.timeMillis).atZone(zone).hour
            hour in HIKE_START_HOUR until HIKE_END_HOUR
        }
    }
}

fun syncRangeOrder(current: String?, ranges: List<String>): List<String> {
    if (current == null) return ranges
    return listOf(current) + ranges.filter { it != current }
}
