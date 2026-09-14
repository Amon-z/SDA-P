package com.schedule.assistant.ui.shifttype

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.prefs.AppSettings
import com.schedule.assistant.data.prefs.SettingsRepository
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.data.repository.RotationPatternRepository
import com.schedule.assistant.domain.CyclePlan
import com.schedule.assistant.domain.CycleScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ShiftTypeViewModel @Inject constructor(
    private val repository: ShiftTypeRepository,
    private val shiftRepository: ShiftRepository,
    private val rotationRepository: RotationPatternRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val types: StateFlow<List<ShiftTypeEntity>> =
        repository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val patterns: StateFlow<List<RotationPatternEntity>> =
        rotationRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    /** 最近一次批量生成前的快照，用于"撤销" */
    private val _undoSnapshot = MutableStateFlow<UndoSnapshot?>(null)
    val undoSnapshot: StateFlow<UndoSnapshot?> = _undoSnapshot.asStateFlow()

    data class UndoSnapshot(
        val start: String,
        val end: String,
        val shifts: List<ShiftEntity>,
        val count: Int
    ) {
        companion object {
            /** 「清除所有排班」用的全区间快照 */
            const val ALL_START = "0000-01-01"
            const val ALL_END = "9999-12-31"
        }
    }

    fun save(
        existing: ShiftTypeEntity?,
        name: String,
        start: String,
        end: String,
        color: Int,
        weight: Int = ShiftTypeEntity.DEFAULT_WEIGHT
    ) {
        if (name.isBlank()) return
        val safeWeight = ShiftTypeEntity.clampWeight(weight)
        viewModelScope.launch {
            if (existing == null) {
                repository.add(name, start, end, color, safeWeight)
            } else {
                repository.update(
                    existing.copy(
                        name = name.trim(),
                        startTime = start,
                        endTime = end,
                        color = color,
                        weight = safeWeight
                    )
                )
            }
        }
    }

    fun delete(type: ShiftTypeEntity) = viewModelScope.launch { repository.delete(type) }

    /**
     * 按周期铺排：整段覆盖区间内已有排班，并记录快照以便撤销。
     *
     * 休息日与休息日权重来自设置；班次权重来自班次类型。
     */
    fun generateCycle(
        start: LocalDate,
        end: LocalDate,
        sequence: List<Long?>,
        anchor: LocalDate,
        onResult: (CyclePlan) -> Unit
    ) {
        viewModelScope.launch {
            val types = repository.getAll()
            val s = settingsRepository.settings.first()
            val plan = CycleScheduler.generate(
                start = start,
                end = end,
                anchor = anchor,
                sequence = sequence,
                types = types,
                restOn = s.restDaysOn,
                restWeight = s.restWeight
            )
            if (plan.shifts.isEmpty()) {
                onResult(plan)
                return@launch
            }
            val startKey = start.toString()
            val endKey = end.toString()
            val previous = shiftRepository.getBetween(startKey, endKey)
            shiftRepository.replaceRange(startKey, endKey, plan.shifts)
            _undoSnapshot.value = UndoSnapshot(startKey, endKey, previous, plan.shifts.size)
            onResult(plan)
        }
    }

    /** 清除所有排班（含手工调整），可用撤销恢复 */
    fun clearAllShifts() {
        viewModelScope.launch {
            val all = shiftRepository.getAll()
            if (all.isEmpty()) return@launch
            shiftRepository.clearAll()
            _undoSnapshot.value = UndoSnapshot(UndoSnapshot.ALL_START, UndoSnapshot.ALL_END, all, all.size)
        }
    }

    fun setRestDaysOn(on: Boolean) = viewModelScope.launch { settingsRepository.setRestDaysOn(on) }

    fun setRestWeight(weight: Int) = viewModelScope.launch { settingsRepository.setRestWeight(weight) }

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
