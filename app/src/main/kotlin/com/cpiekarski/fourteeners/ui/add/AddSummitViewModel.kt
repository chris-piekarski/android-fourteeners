package com.cpiekarski.fourteeners.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpiekarski.fourteeners.data.PeakCatalog
import com.cpiekarski.fourteeners.data.SummitDraft
import com.cpiekarski.fourteeners.data.SummitRepository
import com.cpiekarski.fourteeners.utils.RegisterDate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class AddSummitViewModel(
    private val catalog: PeakCatalog,
    private val repository: SummitRepository
) : ViewModel() {
    data class State(
        val ranges: List<String> = emptyList(),
        val peaks: List<String> = emptyList(),
        val dateText: String = "",
        val startText: String = "",
        val endText: String = "",
        val summited: Boolean = true
    )

    sealed class Effect {
        data object NeedPeak : Effect()
        data object NeedDate : Effect()
        data object Failed : Effect()
        data class SavedSummit(val name: String) : Effect()
        data class SavedAttempt(val name: String) : Effect()
    }

    private val startDate = RegisterDate()
    private var endDate: RegisterDate? = null
    private var dateSet = false
    private var startTimeSet = false
    private var endTimeSet = false
    private var selectedRange: String? = null

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private val _effects = MutableSharedFlow<Effect>(extraBufferCapacity = 1)
    val effects: SharedFlow<Effect> = _effects.asSharedFlow()

    init {
        val ranges = catalog.ranges()
        selectedRange = ranges.firstOrNull()
        publish(ranges, peaksFor(selectedRange))
    }

    fun selectRange(range: String) {
        if (range == selectedRange && _state.value.peaks.isNotEmpty()) return
        selectedRange = range
        publish(_state.value.ranges, peaksFor(range))
    }

    fun onDatePicked(year: Int, month: Int, day: Int) {
        startDate.setDate(month, day, year)
        if (!startTimeSet) {
            startDate.setTime(0, 0, 0)
        }
        endDate?.setDate(month, day, year)
        dateSet = true
        publish(_state.value.ranges, _state.value.peaks)
    }

    fun onStartTimePicked(hour: Int, minute: Int) {
        if (!dateSet) {
            _effects.tryEmit(Effect.NeedDate)
            return
        }
        startDate.setTime(hour, minute, 0)
        startTimeSet = true
        publish(_state.value.ranges, _state.value.peaks)
    }

    fun onEndTimePicked(hour: Int, minute: Int) {
        if (!dateSet) {
            _effects.tryEmit(Effect.NeedDate)
            return
        }
        val end = ensureEndDate()
        end.setTime(hour, minute, 0)
        endTimeSet = true
        publish(_state.value.ranges, _state.value.peaks)
    }

    fun setSummited(summited: Boolean) {
        if (summited == _state.value.summited) return
        _state.value = _state.value.copy(summited = summited)
    }

    fun dateFields(): Triple<Int, Int, Int> {
        return Triple(
            startDate.getIntField(Calendar.YEAR),
            startDate.getIntField(Calendar.MONTH),
            startDate.getIntField(Calendar.DAY_OF_MONTH)
        )
    }

    fun startTimeFields(): Pair<Int, Int> {
        return startDate.getIntField(Calendar.HOUR_OF_DAY) to startDate.getIntField(Calendar.MINUTE)
    }

    fun endTimeFields(): Pair<Int, Int> {
        val end = endDate ?: startDate
        return end.getIntField(Calendar.HOUR_OF_DAY) to end.getIntField(Calendar.MINUTE)
    }

    fun hasDate(): Boolean = dateSet

    fun save(range: String?, peakName: String?, notes: String, proofPath: String? = null) {
        saveSelection(range, peakName, notes, proofPath)
    }

    private fun saveSelection(range: String?, peakName: String?, notes: String, proofPath: String?) {
        if (range.isNullOrBlank() || peakName.isNullOrBlank()) {
            _effects.tryEmit(Effect.NeedPeak)
            return
        }
        if (!dateSet) {
            _effects.tryEmit(Effect.NeedDate)
            return
        }
        val peak = catalog.peak(peakName, range)
        if (peak == null) {
            _effects.tryEmit(Effect.NeedPeak)
            return
        }
        val summited = _state.value.summited
        viewModelScope.launch {
            val saved = repository.save(
                SummitDraft(
                    peak = peak,
                    summited = summited,
                    startTime = startDate.getStrDate(),
                    endTime = if (endTimeSet) ensureEndDate().getStrDate() else null,
                    notes = notes,
                    proofPath = proofPath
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

    private fun peaksFor(range: String?): List<String> {
        if (range == null) return emptyList()
        return catalog.namesInRange(range).orEmpty()
    }

    private fun ensureEndDate(): RegisterDate {
        val existing = endDate
        if (existing != null) return existing
        val created = RegisterDate(startDate.getStrDate())
        endDate = created
        return created
    }

    private fun publish(ranges: List<String>, peaks: List<String>) {
        _state.value = State(
            ranges = ranges,
            peaks = peaks,
            dateText = if (dateSet) displayDate(startDate) else "",
            startText = if (startTimeSet) displayTime(startDate) else "",
            endText = if (endTimeSet) displayTime(ensureEndDate()) else "",
            summited = _state.value.summited
        )
    }

    private fun displayDate(date: RegisterDate): String {
        val month = date.getIntField(Calendar.MONTH) + 1
        val day = date.getIntField(Calendar.DAY_OF_MONTH)
        val year = date.getIntField(Calendar.YEAR)
        return "$month/$day/$year"
    }

    private fun displayTime(date: RegisterDate): String {
        return String.format(
            Locale.US,
            "%d:%02d",
            date.getIntField(Calendar.HOUR_OF_DAY),
            date.getIntField(Calendar.MINUTE)
        )
    }
}
