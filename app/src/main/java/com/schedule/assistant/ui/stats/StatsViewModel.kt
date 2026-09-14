package com.schedule.assistant.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.core.endKey
import com.schedule.assistant.core.startKey
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.domain.IntensityAnalyzer
import com.schedule.assistant.domain.IntensityReport
import com.schedule.assistant.domain.StatsCalculator
import com.schedule.assistant.domain.StatsResult
import com.schedule.assistant.export.ExportManager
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
import java.time.YearMonth
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val shiftRepository: ShiftRepository,
    private val shiftTypeRepository: ShiftTypeRepository,
    private val exportManager: ExportManager
) : ViewModel() {

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    val types: StateFlow<List<ShiftTypeEntity>> =
        shiftTypeRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 当前区间的排班原始列表（明细、导出都用它） */
    val monthShifts: StateFlow<List<ShiftEntity>> =
        _month.flatMapLatest { m ->
            shiftRepository.observeBetween(m.startKey(), m.endKey())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<StatsResult?> =
        monthShifts.map { StatsCalculator.calculate(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 工作强度分析（连续上班、连续夜班、最短休息间隔） */
    val intensity: StateFlow<IntensityReport?> =
        combine(monthShifts, _month) { shifts, m ->
            IntensityAnalyzer.analyze(shifts, m.atDay(1), m.atEndOfMonth())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun rangeLabel(month: YearMonth = _month.value): String =
        "${month.year}年${month.monthValue}月"

    /** 导出结果提示（导出到哪个文件 / 是否没有可分享的应用） */
    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage.asStateFlow()

    fun exportCsv() = viewModelScope.launch {
        runCatching {
            val file = exportManager.exportCsv(monthShifts.value, shiftTypeRepository.getAll(), rangeLabel())
            val shared = exportManager.share(file, "text/csv")
            _exportMessage.value = if (shared) "已导出 ${file.name}"
            else "已导出到 ${file.parentFile?.name}/${file.name}（设备上没有可分享的应用）"
        }.onFailure { _exportMessage.value = "导出失败：${it.message}" }
    }

    fun exportPdf() = viewModelScope.launch {
        runCatching {
            val statsValue = stats.value ?: StatsCalculator.calculate(monthShifts.value)
            val file = exportManager.exportPdf(
                shifts = monthShifts.value,
                types = shiftTypeRepository.getAll(),
                stats = statsValue,
                intensity = intensity.value,
                rangeLabel = rangeLabel()
            )
            val shared = exportManager.share(file, "application/pdf")
            _exportMessage.value = if (shared) "已导出 ${file.name}"
            else "已导出到 ${file.parentFile?.name}/${file.name}（设备上没有可分享的应用）"
        }.onFailure { _exportMessage.value = "导出失败：${it.message}" }
    }

    fun clearExportMessage() {
        _exportMessage.value = null
    }

    fun previousMonth() {
        _month.value = _month.value.minusMonths(1)
    }

    fun nextMonth() {
        _month.value = _month.value.plusMonths(1)
    }
}
