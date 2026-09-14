package com.schedule.assistant.ui.shifttype

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.domain.BatchScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ShiftTypeViewModel @Inject constructor(
    private val repository: ShiftTypeRepository,
    private val shiftRepository: ShiftRepository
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

    /**
     * 一键排班：按周模板铺满区间（整段覆盖）。
     * @param onResult 回调生成的天数；0 表示未生成（区间非法或未选择任何班次）
     */
    fun batchGenerate(
        start: LocalDate,
        end: LocalDate,
        pattern: List<Long?>,
        onResult: (Int) -> Unit
    ) {
        viewModelScope.launch {
            val types = repository.getAll()
            val shifts = BatchScheduler.generate(start, end, pattern, types)
            if (shifts.isEmpty()) {
                onResult(0)
                return@launch
            }
            shiftRepository.replaceRange(start.toString(), end.toString(), shifts)
            onResult(shifts.size)
        }
    }
}
