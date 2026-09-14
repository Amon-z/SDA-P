package com.schedule.assistant.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.core.endKey
import com.schedule.assistant.core.startKey
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.domain.StatsCalculator
import com.schedule.assistant.domain.StatsResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val shiftRepository: ShiftRepository,
    private val shiftTypeRepository: ShiftTypeRepository
) : ViewModel() {

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    val types: StateFlow<List<ShiftTypeEntity>> =
        shiftTypeRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<StatsResult?> =
        _month.flatMapLatest { m ->
            shiftRepository.observeBetween(m.startKey(), m.endKey())
        }.map { StatsCalculator.calculate(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun previousMonth() {
        _month.value = _month.value.minusMonths(1)
    }

    fun nextMonth() {
        _month.value = _month.value.plusMonths(1)
    }
}
