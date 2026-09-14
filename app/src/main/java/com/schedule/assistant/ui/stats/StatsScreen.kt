package com.schedule.assistant.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.schedule.assistant.core.WorkHours
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.IntensityReport
import com.schedule.assistant.export.ShiftExporter
import com.schedule.assistant.ui.components.BarChart
import com.schedule.assistant.ui.components.DonutChart
import kotlin.math.roundToInt

@Composable
fun StatsScreen(viewModel: StatsViewModel = hiltViewModel()) {
    val month by viewModel.month.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val types by viewModel.types.collectAsStateWithLifecycle()
    val intensity by viewModel.intensity.collectAsStateWithLifecycle()
    val monthShifts by viewModel.monthShifts.collectAsStateWithLifecycle()
    val exportMessage by viewModel.exportMessage.collectAsStateWithLifecycle()

    var filterTypeId by remember { mutableStateOf<Long?>(null) }
    var search by remember { mutableStateOf("") }
    var showAllDetail by remember { mutableStateOf(false) }

    val filtered = remember(monthShifts, types, filterTypeId, search) {
        filterShifts(monthShifts, types, filterTypeId, search)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        // ---- 标题与月份切换 ----
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("统计", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = viewModel::previousMonth) { Text("‹") }
            Text("${month.year} 年 ${month.monthValue} 月", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            TextButton(onClick = viewModel::nextMonth) { Text("›") }
        }

        // ---- 导出 ----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = viewModel::exportCsv, modifier = Modifier.weight(1f)) {
                Text("导出 CSV", fontSize = 13.sp)
            }
            OutlinedButton(onClick = viewModel::exportPdf, modifier = Modifier.weight(1f)) {
                Text("导出 PDF 月报", fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        exportMessage?.let { message ->
            Text(
                message,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        val result = stats
        if (result == null || result.totalShifts == 0) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 60.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "这个月还没有排班数据",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        // ---- 工时概览 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("工时概览", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        "${result.totalShifts} 条排班 · ${result.days} 天 · ${result.workedShifts} 条计入工时",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Kpi("${round1(result.totalHours)}", "总工时（小时）", Modifier.weight(1f))
                    Kpi("${round1(result.averageHours)}", "平均每班（小时）", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Kpi(
                        text = result.longest?.let { round1(it.hours) } ?: "—",
                        label = "最长工时",
                        sub = result.longest?.date,
                        modifier = Modifier.weight(1f)
                    )
                    Kpi(
                        text = result.shortest?.let { round1(it.hours) } ?: "—",
                        label = "最短工时",
                        sub = result.shortest?.date,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 工作强度 ----
        intensity?.let { report ->
            IntensityCard(report)
            Spacer(Modifier.height(12.dp))
        }

        // ---- 班次分布 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("班次分布", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val slices = remember(result, types) {
                    result.countByType.mapNotNull { (typeId, count) ->
                        types.firstOrNull { it.id == typeId }?.let { Color(it.color) to count.toFloat() }
                    }
                }
                DonutChart(
                    slices = slices,
                    centerTop = "${result.totalShifts}",
                    centerBottom = "条"
                )
                Spacer(Modifier.height(10.dp))
                result.countByType.forEach { (typeId, count) ->
                    val type = types.firstOrNull { it.id == typeId }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(type?.let { Color(it.color) } ?: Color.Gray)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(type?.name ?: "已删除的班次", fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(
                            "$count · ${(count * 100.0 / result.totalShifts).roundToInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 每日工时 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("每日工时", fontWeight = FontWeight.Bold)
                Text(
                    "柱高按 24 小时比例",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                val barColor = MaterialTheme.colorScheme.primary
                val bars = remember(result, barColor) {
                    result.hoursByDate.entries.sortedBy { it.key }.map { (date, hours) ->
                        Triple(date, hours.toFloat(), barColor)
                    }
                }
                val maxHours = result.hoursByDate.values.maxOrNull()?.toFloat() ?: 1f
                if (bars.isEmpty()) {
                    Text(
                        "本月没有计入工时的排班",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    BarChart(bars = bars, maxValue = maxHours)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 班次明细 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("班次明细", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        "${filtered.size} 条",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))

                // 类型筛选
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { filterTypeId = null },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                    ) {
                        Text(
                            "全部",
                            fontSize = 12.sp,
                            fontWeight = if (filterTypeId == null) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    types.forEach { type ->
                        OutlinedButton(
                            onClick = { filterTypeId = type.id },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                        ) {
                            Text(
                                type.name,
                                fontSize = 12.sp,
                                fontWeight = if (filterTypeId == type.id) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("搜索备注 / 班次 / 日期") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                val visible = if (showAllDetail) filtered else filtered.take(12)
                if (filtered.isEmpty()) {
                    Text(
                        "没有符合条件的排班",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                visible.forEach { shift ->
                    val type = types.firstOrNull { it.id == shift.shiftTypeId }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(type?.let { Color(it.color) } ?: Color.Gray)
                        )
                        Spacer(Modifier.size(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${shift.date} ${ShiftExporter.weekdayOf(shift.date)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (shift.note.isNotBlank()) {
                                Text(
                                    shift.note,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            "${type?.name ?: "已删除"} ${workHoursText(shift)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (filtered.size > 12) {
                    TextButton(onClick = { showAllDetail = !showAllDetail }) {
                        Text(if (showAllDetail) "收起" else "展开全部 ${filtered.size} 条")
                    }
                }
            }
        }
    }
}

@Composable
private fun IntensityCard(report: IntensityReport) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("工作强度", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Kpi("${report.workDays}", "上班天数", Modifier.weight(1f))
                Kpi("${report.restDays}", "休息天数", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Kpi(
                    text = "${report.longestWorkStreak}",
                    label = "最长连续上班（天）",
                    sub = if (report.currentWorkStreak > 1) "当前连上 ${report.currentWorkStreak} 天" else null,
                    modifier = Modifier.weight(1f)
                )
                Kpi(
                    text = "${report.longestNightStreak}",
                    label = "最长连续夜班（天）",
                    sub = "本月夜班 ${report.nightShiftDays} 天",
                    modifier = Modifier.weight(1f)
                )
            }
            report.shortestRestHours?.let { gap ->
                Spacer(Modifier.height(10.dp))
                Text(
                    "最短休息间隔：${ShiftExporter.formatHours(gap)} 小时",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (report.isWorkStreakWarning || report.isNightStreakWarning) {
                Spacer(Modifier.height(8.dp))
                val warnings = buildList {
                    if (report.isWorkStreakWarning) add("连续上班 ${report.longestWorkStreak} 天")
                    if (report.isNightStreakWarning) add("连续夜班 ${report.longestNightStreak} 天")
                }
                Text(
                    "⚠️ " + warnings.joinToString("，") + "，注意休息",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFE53935)
                )
            }
        }
    }
}

@Composable
private fun Kpi(
    text: String,
    label: String,
    modifier: Modifier = Modifier,
    sub: String? = null
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp)
    ) {
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (sub != null) {
            Text(sub, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun filterShifts(
    shifts: List<ShiftEntity>,
    types: List<ShiftTypeEntity>,
    filterTypeId: Long?,
    search: String
): List<ShiftEntity> {
    val byId = types.associateBy { it.id }
    return shifts
        .sortedBy { it.date }
        .filter { filterTypeId == null || it.shiftTypeId == filterTypeId }
        .filter { shift ->
            if (search.isBlank()) return@filter true
            val name = byId[shift.shiftTypeId]?.name ?: ""
            shift.note.contains(search, true) || name.contains(search, true) || shift.date.contains(search)
        }
}

private fun workHoursText(shift: ShiftEntity): String {
    val hours = WorkHours.of(shift.startTime, shift.endTime)
    return if (hours > 0) "${ShiftExporter.formatHours(hours)}h" else "不计工时"
}

private fun round1(value: Double): String {
    val r = (value * 10).roundToInt() / 10.0
    return if (r % 1.0 == 0.0) r.toInt().toString() else r.toString()
}
