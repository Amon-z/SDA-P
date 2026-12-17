package com.schedule.assistant.ui.reminder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.data.db.entity.AlarmEntity
import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.repository.AlarmRepository
import com.schedule.assistant.data.repository.ReminderRuleRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.domain.ReminderOccurrence
import com.schedule.assistant.service.ReminderCoordinator
import com.schedule.assistant.service.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReminderViewModel @Inject constructor(
    private val ruleRepository: ReminderRuleRepository,
    private val shiftTypeRepository: ShiftTypeRepository,
    private val alarmRepository: AlarmRepository,
    private val coordinator: ReminderCoordinator,
    private val scheduler: ReminderScheduler
) : ViewModel() {

    val shiftTypes: StateFlow<List<ShiftTypeEntity>> =
        shiftTypeRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rules: StateFlow<Map<Long, ReminderRuleEntity>> =
        ruleRepository.observeAll()
            // 转成 类型id → 规则 的映射，便于界面按行渲染
            .map { list -> list.associateBy { it.shiftTypeId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val alarms: StateFlow<List<AlarmEntity>> =
        alarmRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _upcoming = MutableStateFlow<List<ReminderOccurrence>>(emptyList())
    val upcoming: StateFlow<List<ReminderOccurrence>> = _upcoming.asStateFlow()

    private val _exactAlarmAllowed = MutableStateFlow(true)
    val exactAlarmAllowed: StateFlow<Boolean> = _exactAlarmAllowed.asStateFlow()

    private var exactPermissionInitialized = false

    init {
        refresh()
        // 规则变化后立即刷新预览（协调器会同时在后台重排系统闹钟）
        viewModelScope.launch {
            ruleRepository.observeAll().collect { refresh() }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val allowed = scheduler.canScheduleExact()
            val permissionChanged = exactPermissionInitialized && allowed != _exactAlarmAllowed.value
            exactPermissionInitialized = true
            _exactAlarmAllowed.value = allowed
            // 用户从系统设置返回并授权/撤回后，立即重排系统闹钟以切换精确/降级模式。
            if (permissionChanged) coordinator.rescheduleNow()
            _upcoming.value = coordinator.upcoming(days = 14)
        }
    }

    /** 页面回到前台时刷新权限与预览，保证从设置页返回后状态立即更新。 */
    fun onResume() = refresh()

    /** 保存某个班次类型的提醒规则 */
    fun setRule(shiftTypeId: Long, leadMinutes: Int, enabled: Boolean) {
        viewModelScope.launch {
            ruleRepository.save(shiftTypeId, leadMinutes, enabled)
            refresh()
        }
    }

    // ---- 独立闹钟（与班次无关的普通闹钟）----

    fun saveAlarm(existing: AlarmEntity?, name: String, timeText: String, repeatDays: Int, vibrate: Boolean) {
        val parts = timeText.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: return
        if (hour !in 0..23 || minute !in 0..59) return
        val minutes = hour * 60 + minute
        viewModelScope.launch {
            if (existing == null) {
                alarmRepository.add(
                    AlarmEntity(
                        name = name.ifBlank { "闹钟" },
                        timeMinutes = minutes,
                        repeatDays = repeatDays,
                        vibrate = vibrate
                    )
                )
            } else {
                alarmRepository.update(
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

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) =
        viewModelScope.launch { alarmRepository.setEnabled(alarm.id, enabled) }

    fun deleteAlarm(alarm: AlarmEntity) = viewModelScope.launch { alarmRepository.delete(alarm) }

    fun disableAllAlarms() = viewModelScope.launch { alarmRepository.disableAll() }
}
