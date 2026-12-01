package com.cpiekarski.fourteeners.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpiekarski.fourteeners.data.PeakCatalog
import com.cpiekarski.fourteeners.data.SummitRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DetailViewModel(
    private val repository: SummitRepository,
    private val catalog: PeakCatalog,
    private val recordId: Long
) : ViewModel() {
    data class State(
        val name: String,
        val place: String,
        val elevationFeet: Int,
        val summited: Boolean,
        val startTime: String?,
        val endTime: String?,
        val notes: String?,
        val proofPath: String?
    )

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()
    private val _deleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val deleted: SharedFlow<Unit> = _deleted.asSharedFlow()

    init {
        viewModelScope.launch {
            val detail = repository.detail(recordId) ?: return@launch
            val county = catalog.peak(detail.name)?.getCounty().orEmpty()
            _state.value = State(
                name = detail.name,
                place = listOf(detail.range, county).filter { it.isNotBlank() }.joinToString(" · "),
                elevationFeet = detail.elevationFeet,
                summited = detail.summited,
                startTime = detail.startTime,
                endTime = detail.endTime,
                notes = detail.notes,
                proofPath = detail.proofPath
            )
        }
    }

    fun delete() {
        viewModelScope.launch {
            repository.delete(recordId)
            _deleted.emit(Unit)
        }
    }
}
