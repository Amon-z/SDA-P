package com.schedule.assistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.core.endKey
import com.schedule.assistant.core.startKey
import com.schedule.assistant.core.toKey
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val shiftRepository: ShiftRepository,
    private val shiftTypeRepository: ShiftTypeRepository
) : ViewModel() {

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val shiftTypes: StateFlow<List<ShiftTypeEntity>> =
        shiftTypeRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 当前月份的班次，按日期索引 */
    val shiftMap: StateFlow<Map<String, ShiftEntity>> =
        _month.flatMapLatest { m ->
            shiftRepository.observeBetween(m.startKey(), m.endKey())
        }.map { list -> list.associateBy { it.date } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** 选中日期的班次 */
    val selectedShift: StateFlow<ShiftEntity?> =
        combine(shiftMap, _selectedDate) { map, date -> map[date.toKey()] }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        if (YearMonth.from(date) != _month.value) _month.value = YearMonth.from(date)
    }

    fun previousMonth() {
        _month.value = _month.value.minusMonths(1)
    }

    fun nextMonth() {
        _month.value = _month.value.plusMonths(1)
    }

    fun goToday() {
        _month.value = YearMonth.now()
        _selectedDate.value = LocalDate.now()
    }

    /** 给选中日期排班（同日已有记录时覆盖） */
    fun assign(type: ShiftTypeEntity) {
        val date = _selectedDate.value.toKey()
        viewModelScope.launch { shiftRepository.setShift(date, type) }
    }

    fun saveNote(note: String) {
        val date = _selectedDate.value.toKey()
        viewModelScope.launch { shiftRepository.updateNote(date, note) }
    }

    fun deleteShift() {
        val date = _selectedDate.value.toKey()
        viewModelScope.launch { shiftRepository.deleteByDate(date) }
    }
}
