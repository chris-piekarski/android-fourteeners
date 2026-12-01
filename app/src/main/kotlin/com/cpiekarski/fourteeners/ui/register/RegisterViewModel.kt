package com.cpiekarski.fourteeners.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpiekarski.fourteeners.data.SummitRecord
import com.cpiekarski.fourteeners.data.SummitRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RegisterViewModel(
    private val repository: SummitRepository
) : ViewModel() {
    private val _records = MutableStateFlow<List<SummitRecord>?>(null)
    val records: StateFlow<List<SummitRecord>?> = _records.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _records.value = repository.records()
        }
    }
}
