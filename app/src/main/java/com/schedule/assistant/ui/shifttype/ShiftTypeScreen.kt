package com.schedule.assistant.ui.shifttype

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.CycleScheduler

private val PRESET_COLORS = listOf(
    0xFF4CAF50, 0xFF2196F3, 0xFFFF9800, 0xFF9C27B0,
    0xFFF44336, 0xFF00BCD4, 0xFF795548, 0xFF607D8B
).map { it.toInt() }

/**
 * 「班次」页：班次类型 + 周期排班入口。
 *
 * 班次类型上的**权重**决定它撞上周末/法定节假日时谁生效（默认 2 > 休息日 1，即照常上班）。
 */
@Composable
fun ShiftTypeScreen(viewModel: ShiftTypeViewModel = hiltViewModel()) {
    val types by viewModel.types.collectAsStateWithLifecycle()
    val patterns by viewModel.patterns.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val undoSnapshot by viewModel.undoSnapshot.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ShiftTypeEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showCycle by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "班次类型",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { showCycle = true }) { Text("⚡ 周期排班") }
            Spacer(Modifier.size(6.dp))
            Button(onClick = { editing = null; showEditor = true }) { Text("＋ 新增") }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "周期排班是主入口：定义 N 天一轮、每天一个班次，再铺到日历上。" +
                "班次上的「权重」决定它撞上周末/节假日时是否照常上班。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 撤销上一次批量操作（铺排 / 清除）——放在顶部，操作完立刻能看到
        val snapshot = undoSnapshot
        if (snapshot != null) {
            Spacer(Modifier.height(10.dp))
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "上次操作涉及 ${snapshot.count} 条排班",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            if (snapshot.start == ShiftTypeViewModel.UndoSnapshot.ALL_START) "已清除全部排班"
                            else "${snapshot.start} ~ ${snapshot.end}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = viewModel::undoLastGeneration) { Text("撤销") }
                    TextButton(onClick = viewModel::dismissUndo) { Text("知道了") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        types.forEach { type ->
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(type.color))
                    )
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(type.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (type.isDefault) {
                                Spacer(Modifier.size(6.dp))
                                Tag("默认")
                            }
                            if (!CycleScheduler.isWorkType(type)) {
                                Spacer(Modifier.size(6.dp))
                                Tag("不计工时")
                            }
                        }
                        Text(
                            "${dash(type.startTime)} – ${dash(type.endTime)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (CycleScheduler.isWorkType(type)) {
                            val low = settings.restDaysOn && type.weight <= settings.restWeight
                            Text(
                                "权重 ${type.weight}" +
                                    if (low) "（不高于休息日，周末/节假日会休息）" else "",
                                fontSize = 11.sp,
                                color = if (low) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(onClick = { editing = type; showEditor = true }) { Text("编辑") }
                    if (!type.isDefault) {
                        Spacer(Modifier.size(6.dp))
                        OutlinedButton(onClick = { viewModel.delete(type) }) { Text("删除") }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { confirmClear = true },
            modifier = Modifier.fillMaxWidth()
        ) { Text("清除所有排班") }
        Text(
            "改完班次时间或周期后，重新点「周期排班」铺一遍就会覆盖重排；想从零开始就清除所有排班。",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    if (showCycle) {
        CycleScheduleDialog(
            types = types,
            patterns = patterns,
            restDaysOn = settings.restDaysOn,
            restWeight = settings.restWeight,
            onDismiss = { showCycle = false },
            onToggleRestDays = viewModel::setRestDaysOn,
            onChangeRestWeight = viewModel::setRestWeight,
            onGenerate = { start, end, sequence, anchor, report ->
                viewModel.generateCycle(start, end, sequence, anchor, report)
            },
            onSavePattern = { pattern -> viewModel.savePattern(pattern) },
            onDeletePattern = { pattern -> viewModel.deletePattern(pattern) }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清除所有排班？") },
            text = {
                Text("会删掉全部已铺排的班（含手工调整）。班次类型、周期模板、提醒设置都会保留，清完可以马上重新铺。")
            },
            confirmButton = {
                TextButton(onClick = { viewModel.clearAllShifts(); confirmClear = false }) { Text("清除") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } }
        )
    }

    if (showEditor) {
        var name by remember { mutableStateOf(editing?.name ?: "") }
        var start by remember { mutableStateOf(if (editing?.startTime == "-") "" else editing?.startTime ?: "08:00") }
        var end by remember { mutableStateOf(if (editing?.endTime == "-") "" else editing?.endTime ?: "18:00") }
        var color by remember { mutableStateOf(editing?.color ?: PRESET_COLORS.first()) }
        var weight by remember { mutableStateOf(editing?.weight ?: ShiftTypeEntity.DEFAULT_WEIGHT) }
        val isWork = start.isNotBlank() && end.isNotBlank()

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editing == null) "新增班次类型" else "编辑班次类型") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("名称") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = start,
                            onValueChange = { start = it },
                            label = { Text("开始 08:00") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = end,
                            onValueChange = { end = it },
                            label = { Text("结束 18:00") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "时间留空表示不计工时（如休息）；结束早于开始按跨天算，例如 24 小时班 08:00 → 08:00",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PRESET_COLORS.forEach { c ->
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(
                                        width = if (c == color) 3.dp else 0.dp,
                                        color = if (c == color) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { color = c }
                            )
                        }
                    }
                    if (isWork) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("权重", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    when {
                                        !settings.restDaysOn -> "（当前关闭了休息日，权重暂时不起作用）"
                                        weight > settings.restWeight ->
                                            "高于休息日权重 ${settings.restWeight}：周末/节假日照常上班"
                                        else ->
                                            "不高于休息日权重 ${settings.restWeight}：周末/节假日那天会休息"
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { weight = ShiftTypeEntity.clampWeight(weight - 1) },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(36.dp)
                            ) { Text("−", fontSize = 16.sp) }
                            Text(
                                "$weight",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            OutlinedButton(
                                onClick = { weight = ShiftTypeEntity.clampWeight(weight + 1) },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(36.dp)
                            ) { Text("＋", fontSize = 16.sp) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.save(
                        existing = editing,
                        name = name,
                        start = start.ifBlank { "-" },
                        end = end.ifBlank { "-" },
                        color = color,
                        weight = weight
                    )
                    showEditor = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun Tag(text: String) {
    Text(
        text,
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}

private fun dash(value: String) = if (value.isBlank() || value == "-") "--" else value
