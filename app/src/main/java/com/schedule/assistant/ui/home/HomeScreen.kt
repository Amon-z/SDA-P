package com.schedule.assistant.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import com.schedule.assistant.core.toKey
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.HolidayCalendar
import com.schedule.assistant.ui.components.DayCell
import com.schedule.assistant.ui.components.MonthCalendar
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HomeScreen(viewModel: HomeViewModel = hiltViewModel()) {
    val month by viewModel.month.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val shiftMap by viewModel.shiftMap.collectAsStateWithLifecycle()
    val selectedShift by viewModel.selectedShift.collectAsStateWithLifecycle()
    val shiftTypes by viewModel.shiftTypes.collectAsStateWithLifecycle()

    var showTypePicker by remember { mutableStateOf(false) }
    var showNoteEditor by remember { mutableStateOf(false) }

    val typeById = remember(shiftTypes) { shiftTypes.associateBy { it.id } }
    val cells = remember(month, shiftMap, typeById) {
        buildCells(month, shiftMap, typeById)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        // ---- 月份切换 ----
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${month.year} 年 ${month.monthValue} 月",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = viewModel::previousMonth) { Text("‹") }
            TextButton(onClick = viewModel::goToday) { Text("今天") }
            TextButton(onClick = viewModel::nextMonth) { Text("›") }
        }

        // ---- 日历 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            MonthCalendar(
                month = month,
                cells = cells,
                selectedDate = selectedDate,
                onSelect = viewModel::selectDate,
                modifier = Modifier.padding(10.dp)
            )
        }

        Spacer(Modifier.height(12.dp))

        // ---- 本月概览 ----
        MonthOverview(month = month, shiftMap = shiftMap, types = shiftTypes)

        Spacer(Modifier.height(12.dp))

        // ---- 选中日期详情 ----
        val dateLabel = "${selectedDate.monthValue} 月 ${selectedDate.dayOfMonth} 日 · 周" +
            listOf("一", "二", "三", "四", "五", "六", "日")[selectedDate.dayOfWeek.value - 1]
        val holiday = HolidayCalendar.of(selectedDate.toKey())
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(dateLabel, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (holiday != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (holiday.isOffDay) "🎉 法定节假日 · ${holiday.name}"
                        else "💼 调休上班日 · ${holiday.name}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (holiday.isOffDay) Color(0xFFE53935)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))

                val shift = selectedShift
                if (shift == null) {
                    Text(
                        "这一天还没有排班",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { showTypePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("开始排班")
                    }
                } else {
                    val type = typeById[shift.shiftTypeId]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(type?.let { Color(it.color) } ?: Color.Gray)
                        )
                        Spacer(Modifier.size(8.dp))
                        Column {
                            Text(type?.name ?: "已删除的班次", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            val hours = WorkHours.of(shift.startTime, shift.endTime)
                            Text(
                                text = timeRangeText(shift) + if (hours > 0) " · ${WorkHours.format(hours)}" else " · 不计工时",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (shift.note.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "📝 ${shift.note}",
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(8.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showTypePicker = true }, modifier = Modifier.weight(1f)) {
                            Text("改班次")
                        }
                        OutlinedButton(onClick = { showNoteEditor = true }, modifier = Modifier.weight(1f)) {
                            Text(if (shift.note.isBlank()) "加备注" else "改备注")
                        }
                        OutlinedButton(onClick = viewModel::deleteShift) { Text("删除") }
                    }
                }
            }
        }
    }

    // ---- 班次类型选择 ----
    if (showTypePicker) {
        AlertDialog(
            onDismissRequest = { showTypePicker = false },
            title = { Text("选择班次类型") },
            text = {
                Column {
                    if (shiftTypes.isEmpty()) {
                        Text("还没有班次类型，请先到「班次」页添加")
                    }
                    shiftTypes.forEach { type ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.assign(type)
                                    showTypePicker = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(type.color))
                            )
                            Spacer(Modifier.size(10.dp))
                            Column {
                                Text(type.name, fontWeight = FontWeight.Medium)
                                Text(
                                    timeRangeText(type.startTime, type.endTime),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTypePicker = false }) { Text("取消") }
            }
        )
    }

    // ---- 备注编辑 ----
    if (showNoteEditor) {
        var note by remember { mutableStateOf(selectedShift?.note ?: "") }
        AlertDialog(
            onDismissRequest = { showNoteEditor = false },
            title = { Text("备注") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    placeholder = { Text("例如：和同事换班、记得带工牌…") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveNote(note.trim())
                    showNoteEditor = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteEditor = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun MonthOverview(
    month: YearMonth,
    shiftMap: Map<String, ShiftEntity>,
    types: List<ShiftTypeEntity>
) {
    val counts = remember(month, shiftMap) {
        shiftMap.values.groupingBy { it.shiftTypeId }.eachCount()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (types.isEmpty()) {
            Text("暂无班次类型", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        types.forEach { type ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(type.color))
                )
                Spacer(Modifier.size(5.dp))
                Text(
                    "${type.name} ${counts[type.id] ?: 0} 天",
                    fontSize = 12.sp
                )
            }
        }
    }
}

private fun buildCells(
    month: YearMonth,
    shiftMap: Map<String, ShiftEntity>,
    typeById: Map<Long, ShiftTypeEntity>
): List<DayCell> {
    val first = month.atDay(1)
    // 周一起始：周一 = 0
    val offset = first.dayOfWeek.value - 1
    val gridStart = first.minusDays(offset.toLong())
    return (0 until 42).map { i ->
        val date = gridStart.plusDays(i.toLong())
        val shift = shiftMap[date.toKey()]
        val type = shift?.let { typeById[it.shiftTypeId] }
        DayCell(
            date = date,
            inMonth = YearMonth.from(date) == month,
            label = type?.name,
            color = type?.let { Color(it.color) },
            holiday = HolidayCalendar.of(date.toKey())
        )
    }
}

private fun timeRangeText(shift: ShiftEntity): String =
    timeRangeText(shift.startTime, shift.endTime)

private fun timeRangeText(start: String, end: String): String {
    val s = if (start.isBlank() || start == "-") "--" else start
    val e = if (end.isBlank() || end == "-") "--" else end
    return "$s – $e"
}
