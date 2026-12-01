package com.cpiekarski.fourteeners.weather

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.cpiekarski.fourteeners.MainActivity
import com.cpiekarski.fourteeners.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class WeatherNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val clock = DateTimeFormatter.ofPattern("h:mm a")

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        manager.createNotificationChannel(channel(LIGHTNING, context.getString(R.string.weather_channel_lightning), NotificationManager.IMPORTANCE_HIGH))
        manager.createNotificationChannel(channel(ALERTS, context.getString(R.string.weather_channel_alerts), NotificationManager.IMPORTANCE_HIGH))
        manager.createNotificationChannel(channel(CHANGES, context.getString(R.string.weather_channel_changes), NotificationManager.IMPORTANCE_DEFAULT))
        manager.createNotificationChannel(channel(WATCH, context.getString(R.string.weather_channel_watch), NotificationManager.IMPORTANCE_LOW))
    }

    fun watching(range: String, checkedAt: Long?): android.app.Notification {
        ensureChannels()
        val text = if (checkedAt == null) {
            context.getString(R.string.weather_watching, range)
        } else {
            val minutes = ((System.currentTimeMillis() - checkedAt) / 60000L).toInt()
            context.getString(R.string.weather_watching_checked, range, minutes)
        }
        return ongoing(text)
    }

    fun offline(savedAt: Long?): android.app.Notification {
        ensureChannels()
        val text = if (savedAt == null) {
            context.getString(R.string.weather_watch_offline)
        } else {
            context.getString(R.string.weather_watch_offline_saved, time(savedAt))
        }
        return ongoing(text)
    }

    fun lightning(peak: String, kilometers: Int, ageMinutes: Int) {
        ensureChannels()
        notify(
            LIGHTNING_ID,
            LIGHTNING,
            context.getString(R.string.weather_lightning_title, peak),
            context.getString(R.string.weather_lightning_body, kilometers, ageMinutes)
        )
    }

    fun alert(event: String, headline: String) {
        ensureChannels()
        notify(ALERT_ID, ALERTS, event, headline.ifBlank { event })
    }

    fun forecastChange(peak: String, reason: String) {
        ensureChannels()
        val body = if (reason == "gust") {
            context.getString(R.string.weather_change_gust, peak)
        } else {
            context.getString(R.string.weather_change_turnaround, peak)
        }
        notify(CHANGE_ID, CHANGES, context.getString(R.string.weather_change_title), body)
    }

    private fun ongoing(text: String): android.app.Notification {
        return NotificationCompat.Builder(context, WATCH)
            .setSmallIcon(R.drawable.ic_nav_weather)
            .setContentTitle(context.getString(R.string.nav_weather))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openWeather())
            .build()
    }

    private fun notify(id: Int, channel: String, title: String, text: String) {
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_nav_weather)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openWeather())
            .build()
        manager.notify(id, notification)
    }

    private fun openWeather(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_WEATHER, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 0, intent, flags)
    }

    private fun time(epoch: Long): String {
        return clock.format(Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()))
    }

    private fun channel(id: String, name: String, importance: Int): NotificationChannel {
        return NotificationChannel(id, name, importance)
    }

    companion object {
        const val WATCH_ID = 1001
        private const val LIGHTNING_ID = 1002
        private const val ALERT_ID = 1003
        private const val CHANGE_ID = 1004
        const val LIGHTNING = "weather_lightning"
        const val ALERTS = "weather_alerts"
        const val CHANGES = "weather_changes"
        const val WATCH = "weather_watch"
    }
}
