package com.schedule.assistant.ui.shifttype

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.repository.ShiftTypeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ShiftTypeViewModel @Inject constructor(
    private val repository: ShiftTypeRepository
) : ViewModel() {

    val types: StateFlow<List<ShiftTypeEntity>> =
        repository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(existing: ShiftTypeEntity?, name: String, start: String, end: String, color: Int) {
        if (name.isBlank()) return
        viewModelScope.launch {
            if (existing == null) {
                repository.add(name, start, end, color)
            } else {
                repository.update(
                    existing.copy(name = name.trim(), startTime = start, endTime = end, color = color)
                )
            }
        }
    }

    fun delete(type: ShiftTypeEntity) = viewModelScope.launch { repository.delete(type) }
}
