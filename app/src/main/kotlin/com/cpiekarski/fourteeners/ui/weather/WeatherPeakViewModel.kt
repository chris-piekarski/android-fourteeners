package com.cpiekarski.fourteeners.ui.weather

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpiekarski.fourteeners.data.weather.DaySlot
import com.cpiekarski.fourteeners.data.weather.HourSlot
import com.cpiekarski.fourteeners.data.weather.RadarFrame
import com.cpiekarski.fourteeners.data.weather.WeatherRepository
import com.cpiekarski.fourteeners.data.weather.WeatherRules
import com.cpiekarski.fourteeners.data.weather.WeatherSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeatherPeakViewModel(
    private val weather: WeatherRepository,
    private val sync: WeatherSync,
    private val peakName: String,
    private val fix: () -> Location?,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {
    data class StrikeRow(val kilometers: Int, val ageMinutes: Int, val timeMillis: Long)

    data class State(
        val name: String,
        val range: String,
        val elevationFeet: Int,
        val empty: Boolean,
        val savedAt: Long?,
        val hourlyStale: Boolean,
        val lightningStale: Boolean,
        val hourly: List<HourSlot>,
        val daily: List<DaySlot>,
        val radar: List<RadarFrame>,
        val strikes: List<StrikeRow>
    )

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            render()
            val snap = weather.peakSnapshot(peakName, clock())
            if (snap != null) {
                sync.sync(fix(), snap.range, weather.activeWatch(clock())?.rangeName)
            }
            render()
        }
    }

    private suspend fun render() {
        val now = clock()
        val snap = weather.peakSnapshot(peakName, now) ?: return
        val strikes = snap.strikes.map { strike ->
            strike to WeatherRules.distanceKm(snap.latitude, snap.longitude, strike.latitude, strike.longitude)
        }.sortedBy { it.second }.take(8)
        _state.value = State(
            name = snap.name,
            range = snap.range,
            elevationFeet = snap.elevationFeet,
            empty = snap.hourlyAt == null,
            savedAt = snap.hourlyAt,
            hourlyStale = WeatherRules.hourlyStale(snap.hourlyAt, now),
            lightningStale = WeatherRules.lightningStale(snap.strikesAt, now),
            hourly = snap.hourly.filter { it.timeMillis >= now - 60L * 60L * 1000L }.take(24),
            daily = snap.daily,
            radar = snap.radar,
            strikes = strikes.map { (strike, km) ->
                StrikeRow(km.toInt(), ((now - strike.timeMillis) / 60000L).toInt().coerceAtLeast(0), strike.timeMillis)
            }
        )
    }
}
