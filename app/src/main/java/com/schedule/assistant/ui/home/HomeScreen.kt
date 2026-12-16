package com.schedule.assistant.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.schedule.assistant.domain.CycleScheduler
import com.schedule.assistant.domain.HolidayCalendar
import com.schedule.assistant.ui.components.DayCell
import com.schedule.assistant.ui.components.DayEntry
import com.schedule.assistant.ui.components.MonthCalendar
import java.time.YearMonth

@Composable
fun HomeScreen(viewModel: HomeViewModel = hiltViewModel()) {
    val month by viewModel.month.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val shiftMap by viewModel.shiftMap.collectAsStateWithLifecycle()
    val selectedShifts by viewModel.selectedShifts.collectAsStateWithLifecycle()
    val shiftTypes by viewModel.shiftTypes.collectAsStateWithLifecycle()

    // 类型选择弹窗：editing 为 null 表示新增，否则表示把这条排班改成别的类型
    var showTypePicker by remember { mutableStateOf(false) }
    var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }
    var noteTarget by remember { mutableStateOf<ShiftEntity?>(null) }

    val typeById = remember(shiftTypes) { shiftTypes.associateBy { it.id } }
    val cells = remember(month, shiftMap, typeById) { buildCells(month, shiftMap, typeById) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        // ---- 月份切换 ----
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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

        // ---- 选中日期详情 ----
        val holiday = HolidayCalendar.of(selectedDate.toKey())
        val restReason = CycleScheduler.restReason(selectedDate)
        val weekday = listOf("一", "二", "三", "四", "五", "六", "日")[selectedDate.dayOfWeek.value - 1]
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${selectedDate.monthValue} 月 ${selectedDate.dayOfMonth} 日 · 周$weekday",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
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

                if (selectedShifts.isEmpty()) {
                    Text(
                        "这一天还没有排班" + if (restReason.isNotBlank()) "（$restReason · 休息）" else "",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { editingShift = null; showTypePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("排一个班") }
                } else {
                    // 一天一个班：只展示第一条；历史遗留的多条仍可逐条删除
                    val shift = selectedShifts.first()
                    ShiftRow(
                        shift = shift,
                        type = typeById[shift.shiftTypeId],
                        onChangeType = { editingShift = shift; showTypePicker = true },
                        onNote = { noteTarget = shift },
                        onDelete = { viewModel.deleteShift(shift.id) }
                    )
                    if (selectedShifts.size > 1) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "另有 ${selectedShifts.size - 1} 条历史的多班次记录，可逐条删除",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (restReason.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "这天是$restReason，但排了班（班次权重高于休息日）",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        MonthOverview(shiftMap = shiftMap, types = shiftTypes)
    }

    // ---- 班次类型选择 ----
    if (showTypePicker) {
        AlertDialog(
            onDismissRequest = { showTypePicker = false; editingShift = null },
            title = { Text(if (editingShift == null) "选择班次类型" else "改成其他班次") },
            text = {
                Column {
                    val workTypes = shiftTypes.filter { CycleScheduler.isWorkType(it) }
                    if (workTypes.isEmpty()) {
                        Text("还没有班次类型，请先到「班次」页添加")
                    }
                    workTypes.forEach { type ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val target = editingShift
                                    if (target == null) viewModel.addShift(type)
                                    else viewModel.changeShiftType(target, type)
                                    showTypePicker = false
                                    editingShift = null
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
                    if (editingShift != null) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.deleteShift(editingShift!!.id)
                                    showTypePicker = false
                                    editingShift = null
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("不排班（休息）", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTypePicker = false; editingShift = null }) { Text("取消") }
            }
        )
    }

    // ---- 备注编辑 ----
    val noteShift = noteTarget
    if (noteShift != null) {
        var note by remember(noteShift.id) { mutableStateOf(noteShift.note) }
        AlertDialog(
            onDismissRequest = { noteTarget = null },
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
                    viewModel.saveNote(noteShift.id, note.trim())
                    noteTarget = null
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { noteTarget = null }) { Text("取消") }
            }
        )
    }
}

/** 单条排班：色点 + 类型名 + 时间 + 工时 + 操作 */
@Composable
private fun ShiftRow(
    shift: ShiftEntity,
    type: ShiftTypeEntity?,
    onChangeType: () -> Unit,
    onNote: () -> Unit,
    onDelete: () -> Unit
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(type?.let { Color(it.color) } ?: Color.Gray)
            )
            Spacer(Modifier.size(8.dp))
            Column(Modifier.weight(1f)) {
                Text(type?.name ?: "已删除的班次", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val hours = WorkHours.of(shift.startTime, shift.endTime)
                Text(
                    text = timeRangeText(shift.startTime, shift.endTime) +
                        if (hours > 0) " · ${WorkHours.format(hours)}" else " · 不计工时",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (shift.note.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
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
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onChangeType, modifier = Modifier.weight(1f)) { Text("改班次") }
            OutlinedButton(onClick = onNote, modifier = Modifier.weight(1f)) {
                Text(if (shift.note.isBlank()) "加备注" else "改备注")
            }
            OutlinedButton(onClick = onDelete) { Text("删除") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MonthOverview(
    shiftMap: Map<String, List<ShiftEntity>>,
    types: List<ShiftTypeEntity>
) {
    val all = remember(shiftMap) { shiftMap.values.flatten() }
    FlowRow(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (types.isEmpty()) {
            Text("暂无班次类型", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        types.forEach { type ->
            val count = all.count { it.shiftTypeId == type.id }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(type.color))
                )
                Spacer(Modifier.size(5.dp))
                Text("${type.name} $count", fontSize = 12.sp)
            }
        }
    }
}

private fun buildCells(
    month: YearMonth,
    shiftMap: Map<String, List<ShiftEntity>>,
    typeById: Map<Long, ShiftTypeEntity>
): List<DayCell> {
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1 // 周一起始
    val gridStart = first.minusDays(offset.toLong())
    return (0 until 42).map { i ->
        val date = gridStart.plusDays(i.toLong())
        val entries = shiftMap[date.toKey()].orEmpty().mapNotNull { shift ->
            typeById[shift.shiftTypeId]?.let { DayEntry(it.name, Color(it.color)) }
        }
        DayCell(
            date = date,
            inMonth = YearMonth.from(date) == month,
            entries = entries,
            holiday = HolidayCalendar.of(date.toKey())
        )
    }
}

private fun timeRangeText(start: String, end: String): String {
    val s = if (start.isBlank() || start == "-") "--" else start
    val e = if (end.isBlank() || end == "-") "--" else end
    return "$s – $e"
}
