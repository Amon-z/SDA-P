package com.schedule.assistant.ui.shifttype

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.data.repository.RotationPatternRepository
import com.schedule.assistant.domain.BatchScheduler
import com.schedule.assistant.domain.RotationScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ShiftTypeViewModel @Inject constructor(
    private val repository: ShiftTypeRepository,
    private val shiftRepository: ShiftRepository,
    private val rotationRepository: RotationPatternRepository
) : ViewModel() {

    val types: StateFlow<List<ShiftTypeEntity>> =
        repository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val patterns: StateFlow<List<RotationPatternEntity>> =
        rotationRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 最近一次批量生成前的快照，用于"撤销" */
    private val _undoSnapshot = MutableStateFlow<UndoSnapshot?>(null)
    val undoSnapshot: StateFlow<UndoSnapshot?> = _undoSnapshot.asStateFlow()

    data class UndoSnapshot(
        val start: String,
        val end: String,
        val shifts: List<ShiftEntity>,
        val count: Int
    )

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
            val startKey = start.toString()
            val endKey = end.toString()
            val previous = shiftRepository.getBetween(startKey, endKey)
            shiftRepository.replaceRange(startKey, endKey, shifts)
            _undoSnapshot.value = UndoSnapshot(startKey, endKey, previous, shifts.size)
            onResult(shifts.size)
        }
    }

    /** 按轮班周期生成（P3）：整段覆盖，并记录快照以便撤销 */
    fun rotationGenerate(
        start: LocalDate,
        end: LocalDate,
        pattern: RotationPatternEntity,
        skipHolidays: Boolean,
        onResult: (shifts: Int, skippedHolidays: Int) -> Unit
    ) {
        viewModelScope.launch {
            val types = repository.getAll()
            val plan = RotationScheduler.generate(
                start = start,
                end = end,
                pattern = pattern,
                types = types,
                skipHolidays = skipHolidays
            )
            if (plan.shifts.isEmpty()) {
                onResult(0, plan.skippedHolidays)
                return@launch
            }
            val startKey = start.toString()
            val endKey = end.toString()
            val previous = shiftRepository.getBetween(startKey, endKey)
            shiftRepository.replaceRange(startKey, endKey, plan.shifts)
            _undoSnapshot.value = UndoSnapshot(startKey, endKey, previous, plan.shifts.size)
            onResult(plan.shifts.size, plan.skippedHolidays)
        }
    }

    fun savePattern(pattern: RotationPatternEntity) =
        viewModelScope.launch { rotationRepository.save(pattern) }

    fun deletePattern(pattern: RotationPatternEntity) =
        viewModelScope.launch { rotationRepository.delete(pattern) }

    /** 撤销上一次批量生成：把区间恢复成生成前的样子 */
    fun undoLastGeneration() {
        val snapshot = _undoSnapshot.value ?: return
        viewModelScope.launch {
            shiftRepository.replaceRange(snapshot.start, snapshot.end, snapshot.shifts)
            _undoSnapshot.value = null
        }
    }

    fun dismissUndo() {
        _undoSnapshot.value = null
    }
}
