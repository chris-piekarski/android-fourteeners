package com.cpiekarski.fourteeners.weather

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.data.weather.WeatherRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class WeatherWatchService : Service() {
    private val job = SupervisorJob()
    private val scope = CoroutineScope(job + Dispatchers.IO)
    private var loop: Job? = null
    private val running = AtomicBoolean(false)
    private var lastLightningNoticeAt: Long? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notifier = WeatherNotifier(this)
        val startup = notifier.watching(getString(com.cpiekarski.fourteeners.R.string.nav_weather), null)
        foreground(startup)
        if (!running.compareAndSet(false, true)) return START_STICKY
        loop = scope.launch {
            val app = application as SummitRegister
            while (isActive) {
                val now = System.currentTimeMillis()
                val watch = app.container.weatherRepository.activeWatch(now)
                if (watch == null) {
                    stopSelf()
                    break
                }
                val online = app.container.weatherClient.online()
                if (!online) {
                    val saved = app.container.weatherRepository.newestForecastAt()
                    val paused = notifier.offline(saved)
                    foreground(paused)
                    delay(CHECK_MS)
                    continue
                }
                val fix = app.container.currentFix()
                val outcome = app.container.weatherSync.sync(fix, watch.rangeName, watch.rangeName)
                val peaks = app.container.catalog.peaksInRange(watch.rangeName)
                val notified = outcome.newStrikes.map { it.id }
                    .filter { app.container.weatherRepository.notified(it) }
                    .toSet()
                val chosen = WeatherRules.chooseStrikes(
                    strikes = outcome.newStrikes,
                    peaks = peaks,
                    phoneLat = fix?.latitude,
                    phoneLon = fix?.longitude,
                    lastNoticeAt = lastLightningNoticeAt,
                    now = now,
                    notifiedIds = notified
                )
                chosen.forEach { strike ->
                    val nearest = peaks.minByOrNull { peak ->
                        WeatherRules.distanceKm(peak.getLatitude(), peak.getLongitude(), strike.latitude, strike.longitude)
                    }
                    val km = nearest?.let { peak ->
                        WeatherRules.distanceKm(peak.getLatitude(), peak.getLongitude(), strike.latitude, strike.longitude).toInt()
                    } ?: 0
                    val age = ((now - strike.timeMillis) / 60000L).toInt().coerceAtLeast(0)
                    notifier.lightning(nearest?.getName() ?: watch.rangeName, km, age)
                    lastLightningNoticeAt = now
                }
                outcome.newStrikes.forEach { strike ->
                    val nearSummit = peaks.any { peak ->
                        WeatherRules.distanceKm(
                            peak.getLatitude(),
                            peak.getLongitude(),
                            strike.latitude,
                            strike.longitude
                        ) <= WeatherRules.STRIKE_SUMMIT_KM
                    }
                    val nearPhone = fix != null && WeatherRules.distanceKm(
                        fix.latitude,
                        fix.longitude,
                        strike.latitude,
                        strike.longitude
                    ) <= WeatherRules.STRIKE_PHONE_KM
                    if (nearSummit || nearPhone) app.container.weatherRepository.markNotified(strike.id)
                }
                outcome.newAlerts.forEach { (_, alert) -> notifier.alert(alert.event, alert.headline) }
                outcome.changes.forEach { change -> notifier.forecastChange(change.peakName, change.reason) }
                val checked = notifier.watching(watch.rangeName, now)
                foreground(checked)
                delay(CHECK_MS)
            }
        }
        return START_STICKY
    }

    private fun foreground(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                WeatherNotifier.WATCH_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(WeatherNotifier.WATCH_ID, notification)
        }
    }

    override fun onDestroy() {
        running.set(false)
        loop?.cancel()
        job.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHECK_MS = 2L * 60L * 1000L
    }
}
