package com.cpiekarski.fourteeners.ui.hike

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpiekarski.fourteeners.data.HikeLocation
import com.cpiekarski.fourteeners.data.PeakCatalog
import com.cpiekarski.fourteeners.data.SummitDraft
import com.cpiekarski.fourteeners.data.SummitRepository
import android.location.Location
import com.cpiekarski.fourteeners.data.weather.HikeWeather
import com.cpiekarski.fourteeners.utils.Mountain
import com.cpiekarski.fourteeners.utils.RegisterDate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HikeViewModel(
    private val catalog: PeakCatalog,
    private val repository: SummitRepository,
    private val location: HikeLocation,
    private val readWeather: suspend (String) -> HikeWeather = { HikeWeather.None }
) : ViewModel() {
    enum class Header {
        NEAREST,
        NO_PERMISSION,
        NO_FIX,
        ALL
    }

    data class ListedPeak(
        val mountain: Mountain,
        val miles: Float?
    )

    data class State(
        val header: Header,
        val peaks: List<ListedPeak>,
        val showingAll: Boolean
    )

    sealed class Effect {
        data class SavedSummit(val name: String) : Effect()
        data class SavedAttempt(val name: String) : Effect()
        data object Failed : Effect()
    }

    private var showingAll = false
    private val _state = MutableStateFlow(State(Header.NO_PERMISSION, emptyList(), false))
    val state: StateFlow<State> = _state.asStateFlow()
    private val _effects = MutableSharedFlow<Effect>(extraBufferCapacity = 1)
    val effects: SharedFlow<Effect> = _effects.asSharedFlow()

    init {
        location.onUpdate = { refresh() }
        refresh()
    }

    fun onScreenVisible() {
        if (location.hasPermission()) {
            location.start()
        }
        refresh()
    }

    fun toggleCatalog() {
        showingAll = !showingAll
        refresh()
    }

    suspend fun hikeWeather(name: String): HikeWeather = readWeather(name)

    fun save(peak: Mountain, summited: Boolean) {
        viewModelScope.launch {
            val fix = location.current()
            val saved = repository.save(
                SummitDraft(
                    peak = peak,
                    summited = summited,
                    startTime = RegisterDate().getStrDate(),
                    startLatitude = fix?.latitude,
                    startLongitude = fix?.longitude,
                    startAccuracyMeters = fix?.accuracy?.toInt()
                )
            )
            val effect = when {
                !saved -> Effect.Failed
                summited -> Effect.SavedSummit(peak.getName())
                else -> Effect.SavedAttempt(peak.getName())
            }
            _effects.emit(effect)
        }
    }

    override fun onCleared() {
        location.onUpdate = null
        location.stop()
        super.onCleared()
    }

    private fun refresh() {
        val fix = location.current()
        val mountains = if (showingAll) {
            catalog.all().sortedWith(compareBy({ it.getRange() }, { it.getName() }))
        } else {
            catalog.nearest(fix, NEAREST_LIMIT)
        }
        val peaks = mountains.map { mountain -> ListedPeak(mountain, milesBetween(fix, mountain)) }
        val header = when {
            showingAll -> Header.ALL
            fix != null -> Header.NEAREST
            location.hasPermission() -> Header.NO_FIX
            else -> Header.NO_PERMISSION
        }
        _state.value = State(header, peaks, showingAll)
    }

    private fun milesBetween(fix: Location?, mountain: Mountain): Float? {
        if (fix == null) return null
        val point = Location("peak").apply {
            latitude = mountain.getLatitude()
            longitude = mountain.getLongitude()
        }
        return fix.distanceTo(point) / METERS_PER_MILE
    }

    companion object {
        private const val NEAREST_LIMIT = 10
        private const val METERS_PER_MILE = 1609.344f
    }
}
