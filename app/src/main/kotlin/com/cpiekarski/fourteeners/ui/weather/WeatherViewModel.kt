package com.cpiekarski.fourteeners.ui.weather

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpiekarski.fourteeners.data.PeakCatalog
import com.cpiekarski.fourteeners.data.weather.PeakSnapshot
import com.cpiekarski.fourteeners.data.weather.WeatherRepository
import com.cpiekarski.fourteeners.data.weather.WeatherRules
import com.cpiekarski.fourteeners.data.weather.WeatherSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.ZoneId

class WeatherViewModel(
    private val catalog: PeakCatalog,
    private val weather: WeatherRepository,
    private val sync: WeatherSync,
    private val fix: () -> Location?,
    private val lastRange: () -> String?,
    private val rememberRange: (String) -> Unit,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val zone: ZoneId = ZoneId.systemDefault()
) : ViewModel() {
    data class Row(
        val name: String,
        val elevationFeet: Int,
        val turnaroundAt: Long?,
        val gustMph: Int?,
        val strikeKilometers: Int?,
        val strikeAgeMinutes: Int?,
        val hasForecast: Boolean
    )

    data class State(
        val range: String,
        val ranges: List<String>,
        val empty: Boolean,
        val savedAt: Long?,
        val hourlyStale: Boolean,
        val lightningStale: Boolean,
        val watching: Boolean,
        val rows: List<Row>
    )

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val range = startingRange()
            render(range)
            sync.sync(fix(), range, weather.activeWatch(clock())?.rangeName) { finished ->
                if (finished == range) render(range)
            }
            render(range)
        }
    }

    fun show(range: String) {
        viewModelScope.launch(Dispatchers.IO) {
            rememberRange(range)
            render(range)
            sync.sync(fix(), range, weather.activeWatch(clock())?.rangeName) { finished ->
                if (finished == range) render(range)
            }
            render(range)
        }
    }

    suspend fun toggleWatch(range: String): Boolean {
        val now = clock()
        val current = weather.watch(range)
        val enabled = current?.enabled != true
        weather.setWatch(
            range = range,
            enabled = enabled,
            armedUntil = WeatherRules.endOfLocalDay(now, zone),
            radiusKm = WeatherRules.STRIKE_SUMMIT_KM
        )
        render(range)
        return enabled
    }

    private fun startingRange(): String {
        return sync.currentRange(fix(), lastRange(), null) ?: catalog.ranges().first()
    }

    private suspend fun render(range: String) {
        rememberRange(range)
        val now = clock()
        val snaps = weather.rangeSnapshot(range, now)
        val savedAt = snaps.mapNotNull { it.hourlyAt }.maxOrNull()
        val strikesAt = snaps.mapNotNull { it.strikesAt }.maxOrNull()
        _state.value = State(
            range = range,
            ranges = catalog.ranges(),
            empty = snaps.all { it.hourlyAt == null },
            savedAt = savedAt,
            hourlyStale = WeatherRules.hourlyStale(savedAt, now),
            lightningStale = WeatherRules.lightningStale(strikesAt, now),
            watching = weather.watch(range)?.enabled == true && (weather.watch(range)?.armedUntil ?: 0L) > now,
            rows = snaps.map { row(it, now) }
        )
    }

    private fun row(snap: PeakSnapshot, now: Long): Row {
        val nearest = snap.strikes.minByOrNull { strike ->
            WeatherRules.distanceKm(snap.latitude, snap.longitude, strike.latitude, strike.longitude)
        }
        val kilometers = nearest?.let { strike ->
            WeatherRules.distanceKm(snap.latitude, snap.longitude, strike.latitude, strike.longitude).toInt()
        }
        val age = nearest?.let { ((now - it.timeMillis) / 60000L).toInt().coerceAtLeast(0) }
        return Row(
            name = snap.name,
            elevationFeet = snap.elevationFeet,
            turnaroundAt = WeatherRules.turnaround(snap.hourly),
            gustMph = WeatherRules.strongestGust(snap.hourly, zone),
            strikeKilometers = kilometers,
            strikeAgeMinutes = age,
            hasForecast = snap.hourlyAt != null
        )
    }
}
