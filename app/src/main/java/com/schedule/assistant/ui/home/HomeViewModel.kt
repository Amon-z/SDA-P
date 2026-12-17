package com.schedule.assistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.core.toKey
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.domain.CycleScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val shiftRepository: ShiftRepository,
    private val shiftTypeRepository: ShiftTypeRepository
) : ViewModel() {

    private val _viewMode = MutableStateFlow(CalendarViewMode.MONTH)
    val viewMode: StateFlow<CalendarViewMode> = _viewMode.asStateFlow()

    private val initialDate = LocalDate.now()

    /** 当前选中的日期：日历浏览翻页时保持不变，只有手动点选日期才改变。 */
    private val _selectedDate = MutableStateFlow(initialDate)
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    /** 当前日历视图所在周期，用于控制 Pager、标题和周期汇总。 */
    private val _viewDate = MutableStateFlow(initialDate)
    val viewDate: StateFlow<LocalDate> = _viewDate.asStateFlow()

    private val _batchMode = MutableStateFlow(false)
    val batchMode: StateFlow<Boolean> = _batchMode.asStateFlow()

    private val _selectedBatchDates = MutableStateFlow<Set<String>>(emptySet())
    val selectedBatchDates: StateFlow<Set<String>> = _selectedBatchDates.asStateFlow()

    private val _undoSnapshot = MutableStateFlow<BatchUndoSnapshot?>(null)
    val undoSnapshot: StateFlow<BatchUndoSnapshot?> = _undoSnapshot.asStateFlow()

    val shiftTypes: StateFlow<List<ShiftTypeEntity>> =
        shiftTypeRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * 当前日期周期的班次，以及前后相邻周期，供横向滑动时预渲染。
     * 按当前视图粒度扩展查询范围，避免翻到相邻月/周/日后空白。
     */
    val shiftMap: StateFlow<Map<String, List<ShiftEntity>>> =
        combine(_viewMode, _viewDate) { mode, date ->
            CalendarPeriods.expandedRange(mode, date)
        }
            .distinctUntilChanged()
            .flatMapLatest { (start, end) ->
                shiftRepository.observeBetween(start.toKey(), end.toKey())
            }
            .map { list -> list.groupBy { it.date } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** 选中日期的全部班次 */
    val selectedShifts: StateFlow<List<ShiftEntity>> =
        _selectedDate
            .flatMapLatest { date ->
                val key = date.toKey()
                shiftRepository.observeBetween(key, key)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setViewMode(mode: CalendarViewMode) {
        _viewMode.value = mode
        // 日视图只有一个日期，进入时回到当前选中日，避免视图与下方详情指向不同日期。
        if (mode == CalendarViewMode.DAY) {
            _viewDate.value = _selectedDate.value
        }
    }

    /** 手动点击日历日期：选中该日并切到它所在的周期。 */
    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        _viewDate.value = date
    }

    /**
     * 顶部左右箭头：按当前视图切换上/下一月、周或一天。
     * 月/周视图仅浏览周期，不改变选中日期；日视图切换日期时同步更新选中日。
     */
    fun navigatePeriod(delta: Int) {
        val mode = _viewMode.value
        val nextDate = CalendarPeriods.navigated(mode, _viewDate.value, delta)
        _viewDate.value = nextDate
        if (mode == CalendarViewMode.DAY) {
            _selectedDate.value = nextDate
        }
    }

    fun goToday() {
        val today = LocalDate.now()
        _selectedDate.value = today
        _viewDate.value = today
    }

    /** 横向滑动停稳后，把 Pager 页号回写到当前视图周期。 */
    fun onPagerSettled(mode: CalendarViewMode, page: Int) {
        if (mode != _viewMode.value) return
        val nextDate = CalendarPager.dateForPage(mode, page, _viewDate.value)
        _viewDate.value = nextDate
        if (mode == CalendarViewMode.DAY) {
            _selectedDate.value = nextDate
        }
    }

    // ---- 批量编辑 ----

    fun setBatchMode(enabled: Boolean) {
        _batchMode.value = enabled
        _selectedBatchDates.value = emptySet()
    }

    fun toggleBatchDate(date: LocalDate) {
        if (!_batchMode.value) return
        val key = date.toKey()
        _selectedBatchDates.update { selected ->
            if (key in selected) selected - key else selected + key
        }
    }

    fun selectAllCurrentPeriod() {
        if (!_batchMode.value) return
        val period = CalendarPeriods.of(_viewMode.value, _viewDate.value)
        val periodKeys = CalendarPeriods.dates(period).map { it.toKey() }.toSet()
        _selectedBatchDates.update { it + periodKeys }
    }

    fun clearBatchSelection() {
        _selectedBatchDates.value = emptySet()
    }

    fun setBatchShift(type: ShiftTypeEntity) {
        if (!_batchMode.value || !CycleScheduler.isWorkType(type)) return
        val dates = _selectedBatchDates.value
        if (dates.isEmpty()) return
        viewModelScope.launch {
            val before = shiftRepository.getByDates(dates)
            shiftRepository.setShiftOnDates(dates, type)
            _undoSnapshot.value = BatchUndoSnapshot(
                dates = dates,
                shifts = before,
                message = "已将 ${dates.size} 天设为「${type.name}」"
            )
            _selectedBatchDates.value = emptySet()
            _batchMode.value = false
        }
    }

    fun clearBatchShifts() {
        if (!_batchMode.value) return
        val dates = _selectedBatchDates.value
        if (dates.isEmpty()) return
        viewModelScope.launch {
            val before = shiftRepository.getByDates(dates)
            shiftRepository.clearDates(dates)
            _undoSnapshot.value = BatchUndoSnapshot(
                dates = dates,
                shifts = before,
                message = "已清除 ${dates.size} 天的班次"
            )
            _selectedBatchDates.value = emptySet()
            _batchMode.value = false
        }
    }

    fun undoBatchOperation() {
        val snapshot = _undoSnapshot.value ?: return
        viewModelScope.launch {
            shiftRepository.replaceDates(snapshot.dates, snapshot.shifts)
            _undoSnapshot.value = null
        }
    }

    fun dismissUndo() {
        _undoSnapshot.value = null
    }

    // ---- 单日排班编辑 ----

    /** 给选中日期追加一条排班（P2：一天可以多条） */
    fun addShift(type: ShiftTypeEntity) {
        val date = _selectedDate.value.toKey()
        viewModelScope.launch { shiftRepository.addShift(date, type) }
    }

    /** 把某条排班改成另一种班次类型 */
    fun changeShiftType(shift: ShiftEntity, type: ShiftTypeEntity) {
        viewModelScope.launch {
            shiftRepository.updateShift(
                shift.copy(
                    shiftTypeId = type.id,
                    startTime = type.startTime,
                    endTime = type.endTime
                )
            )
        }
    }

    fun saveNote(shiftId: Long, note: String) {
        viewModelScope.launch { shiftRepository.updateNote(shiftId, note) }
    }

    fun deleteShift(shiftId: Long) {
        viewModelScope.launch { shiftRepository.deleteShift(shiftId) }
    }
}
