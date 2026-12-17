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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import java.time.LocalDate

@Composable
fun HomeScreen(viewModel: HomeViewModel = hiltViewModel()) {
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val viewDate by viewModel.viewDate.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val shiftMap by viewModel.shiftMap.collectAsStateWithLifecycle()
    val selectedShifts by viewModel.selectedShifts.collectAsStateWithLifecycle()
    val shiftTypes by viewModel.shiftTypes.collectAsStateWithLifecycle()
    val batchMode by viewModel.batchMode.collectAsStateWithLifecycle()
    val selectedBatchDates by viewModel.selectedBatchDates.collectAsStateWithLifecycle()
    val undoSnapshot by viewModel.undoSnapshot.collectAsStateWithLifecycle()

    // 单条排班弹窗：editing 为 null 表示新增，否则表示把这条排班改成别的类型
    var showTypePicker by remember { mutableStateOf(false) }
    var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }
    var noteTarget by remember { mutableStateOf<ShiftEntity?>(null) }

    // 批量操作弹窗
    var showBatchTypePicker by remember { mutableStateOf(false) }
    var pendingBatchType by remember { mutableStateOf<ShiftTypeEntity?>(null) }
    var showClearBatchConfirm by remember { mutableStateOf(false) }

    val typeById = remember(shiftTypes) { shiftTypes.associateBy { it.id } }
    val workTypes = remember(shiftTypes) { shiftTypes.filter(CycleScheduler::isWorkType) }
    val currentPeriod = remember(viewMode, viewDate) {
        CalendarPeriods.of(viewMode, viewDate)
    }
    val currentPeriodShiftMap = remember(currentPeriod, shiftMap) {
        val startKey = currentPeriod.startDate.toKey()
        val endKey = currentPeriod.endDate.toKey()
        shiftMap.filterKeys { key -> key in startKey..endKey }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        // ---- 周期标题与切换箭头 ----
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = CalendarPeriods.title(viewMode, viewDate),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { viewModel.navigatePeriod(-1) }) { Text("‹") }
            TextButton(onClick = viewModel::goToday) { Text("今天") }
            TextButton(onClick = { viewModel.navigatePeriod(1) }) { Text("›") }
        }

        // ---- 月 / 周 / 日视图切换 + 批量入口 ----
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CalendarViewMode.entries.forEach { mode ->
                FilterChip(
                    selected = viewMode == mode,
                    onClick = { viewModel.setViewMode(mode) },
                    label = { Text(mode.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { viewModel.setBatchMode(!batchMode) }) {
                Text(if (batchMode) "完成" else "批量")
            }
        }

        Spacer(Modifier.height(8.dp))

        // ---- 日历（可左右滑动切周期）----
        CalendarPagerSection(
            viewMode = viewMode,
            viewDate = viewDate,
            selectedDate = selectedDate,
            shiftMap = shiftMap,
            types = shiftTypes,
            batchMode = batchMode,
            selectedBatchDates = selectedBatchDates,
            onDateClick = { date ->
                if (batchMode) viewModel.toggleBatchDate(date) else viewModel.selectDate(date)
            },
            onPagerSettled = viewModel::onPagerSettled,
            modifier = Modifier.fillMaxWidth()
        )

        if (undoSnapshot != null) {
            Spacer(Modifier.height(10.dp))
            BatchUndoCard(
                snapshot = undoSnapshot!!,
                onUndo = viewModel::undoBatchOperation,
                onDismiss = viewModel::dismissUndo
            )
        }

        Spacer(Modifier.height(12.dp))

        if (batchMode) {
            BatchOperationCard(
                selectedCount = selectedBatchDates.size,
                canSetShift = workTypes.isNotEmpty(),
                onSelectAll = viewModel::selectAllCurrentPeriod,
                onClearSelection = viewModel::clearBatchSelection,
                onSetShift = { showBatchTypePicker = true },
                onClearShifts = { showClearBatchConfirm = true },
                onDone = { viewModel.setBatchMode(false) }
            )
        } else {
            SelectedDayDetail(
                selectedDate = selectedDate,
                selectedShifts = selectedShifts,
                typeById = typeById,
                onAddShift = {
                    editingShift = null
                    showTypePicker = true
                },
                onChangeType = { shift ->
                    editingShift = shift
                    showTypePicker = true
                },
                onNote = { shift -> noteTarget = shift },
                onDelete = viewModel::deleteShift
            )
        }

        Spacer(Modifier.height(12.dp))
        MonthOverview(shiftMap = currentPeriodShiftMap, types = shiftTypes)
    }

    // ---- 单条班次类型选择 ----
    if (showTypePicker) {
        AlertDialog(
            onDismissRequest = { showTypePicker = false; editingShift = null },
            title = { Text(if (editingShift == null) "选择班次类型" else "改成其他班次") },
            text = {
                Column {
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

    // ---- 批量：选择要覆盖的班次类型 ----
    if (showBatchTypePicker) {
        AlertDialog(
            onDismissRequest = { showBatchTypePicker = false },
            title = { Text("批量设为班次") },
            text = {
                Column {
                    Text(
                        text = "将所选 ${selectedBatchDates.size} 天设置为：",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    if (workTypes.isEmpty()) {
                        Text("还没有可用的工作班次类型，请先到「班次」页添加。")
                    }
                    workTypes.forEach { type ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pendingBatchType = type
                                    showBatchTypePicker = false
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
                TextButton(onClick = { showBatchTypePicker = false }) { Text("取消") }
            }
        )
    }

    // ---- 批量覆盖确认 ----
    val batchTypeToApply = pendingBatchType
    if (batchTypeToApply != null) {
        AlertDialog(
            onDismissRequest = { pendingBatchType = null },
            title = { Text("确认覆盖") },
            text = {
                Text(
                    "将把所选 ${selectedBatchDates.size} 天设置为「${batchTypeToApply.name}」，" +
                        "原有排班和备注会被覆盖。操作后仍可撤销。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setBatchShift(batchTypeToApply)
                    pendingBatchType = null
                }) { Text("覆盖") }
            },
            dismissButton = {
                TextButton(onClick = { pendingBatchType = null }) { Text("取消") }
            }
        )
    }

    // ---- 批量清除确认 ----
    if (showClearBatchConfirm) {
        AlertDialog(
            onDismissRequest = { showClearBatchConfirm = false },
            title = { Text("确认清除") },
            text = {
                Text("将清除所选 ${selectedBatchDates.size} 天的全部排班，操作后仍可撤销。")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearBatchShifts()
                    showClearBatchConfirm = false
                }) { Text("清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearBatchConfirm = false }) { Text("取消") }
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

@Composable
private fun SelectedDayDetail(
    selectedDate: LocalDate,
    selectedShifts: List<ShiftEntity>,
    typeById: Map<Long, ShiftTypeEntity>,
    onAddShift: () -> Unit,
    onChangeType: (ShiftEntity) -> Unit,
    onNote: (ShiftEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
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
                Button(onClick = onAddShift, modifier = Modifier.fillMaxWidth()) { Text("排一个班") }
            } else {
                // 一天一个班：只展示第一条；历史遗留的多条仍可逐条删除
                val shift = selectedShifts.first()
                ShiftRow(
                    shift = shift,
                    type = typeById[shift.shiftTypeId],
                    onChangeType = { onChangeType(shift) },
                    onNote = { onNote(shift) },
                    onDelete = { onDelete(shift.id) }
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchOperationCard(
    selectedCount: Int,
    canSetShift: Boolean,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onSetShift: () -> Unit,
    onClearShifts: () -> Unit,
    onDone: () -> Unit
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("批量编辑", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "已选 $selectedCount 天",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDone) { Text("完成") }
            }
            Text(
                "点击日历中的日期可多选；批量设为班次会覆盖所选日期原有排班和备注，清除只删除所选日期的班次。",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onSetShift, enabled = selectedCount > 0 && canSetShift) {
                    Text("设为班次")
                }
                OutlinedButton(onClick = onClearShifts, enabled = selectedCount > 0) {
                    Text("清除班次")
                }
                OutlinedButton(onClick = onSelectAll) { Text("全选当前周期") }
                OutlinedButton(onClick = onClearSelection, enabled = selectedCount > 0) {
                    Text("清空选择")
                }
            }
            if (!canSetShift) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "还没有可用的工作班次类型，请先到「班次」页添加。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BatchUndoCard(
    snapshot: BatchUndoSnapshot,
    onUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = snapshot.message,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onUndo) { Text("撤销") }
                TextButton(onClick = onDismiss) { Text("知道了") }
            }
        }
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

private fun timeRangeText(start: String, end: String): String {
    val s = if (start.isBlank() || start == "-") "--" else start
    val e = if (end.isBlank() || end == "-") "--" else end
    return "$s – $e"
}
