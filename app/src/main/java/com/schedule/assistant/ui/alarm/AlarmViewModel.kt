package com.schedule.assistant.ui.alarm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.data.db.entity.AlarmEntity
import com.schedule.assistant.data.repository.AlarmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlarmViewModel @Inject constructor(
    private val repository: AlarmRepository
) : ViewModel() {

    val alarms: StateFlow<List<AlarmEntity>> =
        repository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(existing: AlarmEntity?, name: String, timeText: String, repeatDays: Int, vibrate: Boolean) {
        val parts = timeText.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: return
        if (hour !in 0..23 || minute !in 0..59) return
        val minutes = hour * 60 + minute
        viewModelScope.launch {
            if (existing == null) {
                repository.add(
                    AlarmEntity(
                        name = name.ifBlank { "闹钟" },
                        timeMinutes = minutes,
                        repeatDays = repeatDays,
                        vibrate = vibrate
                    )
                )
            } else {
                repository.update(
                    existing.copy(
                        name = name.ifBlank { "闹钟" },
                        timeMinutes = minutes,
                        repeatDays = repeatDays,
                        vibrate = vibrate
                    )
                )
            }
        }
    }

    fun toggle(alarm: AlarmEntity, enabled: Boolean) =
        viewModelScope.launch { repository.setEnabled(alarm.id, enabled) }

    fun delete(alarm: AlarmEntity) = viewModelScope.launch { repository.delete(alarm) }

    fun disableAll() = viewModelScope.launch { repository.disableAll() }
}
