package com.schedule.assistant.ui.shifttype

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.schedule.assistant.domain.BatchScheduler
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import java.time.LocalDate

private val PRESET_COLORS = listOf(
    0xFF4CAF50, 0xFF2196F3, 0xFFFF9800, 0xFF9C27B0,
    0xFFF44336, 0xFF00BCD4, 0xFF795548, 0xFF607D8B
).map { it.toInt() }

@Composable
fun ShiftTypeScreen(viewModel: ShiftTypeViewModel = hiltViewModel()) {
    val types by viewModel.types.collectAsStateWithLifecycle()
    val patterns by viewModel.patterns.collectAsStateWithLifecycle()
    val undoSnapshot by viewModel.undoSnapshot.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ShiftTypeEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showBatch by remember { mutableStateOf(false) }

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
            Button(onClick = { showBatch = true }) { Text("⚡ 一键排班") }
            Spacer(Modifier.size(6.dp))
            Button(onClick = { editing = null; showEditor = true }) { Text("＋ 新增") }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "班次类型决定日历颜色与默认起止时间；内置的默认类型不能删除。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
                                Text(
                                    "默认",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            "${dash(type.startTime)} – ${dash(type.endTime)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { editing = type; showEditor = true }) { Text("编辑") }
                    if (!type.isDefault) {
                        Spacer(Modifier.size(6.dp))
                        OutlinedButton(onClick = { viewModel.delete(type) }) { Text("删除") }
                    }
                }
            }
        }
    }

    if (showBatch) {
        BatchScheduleDialog(
            types = types,
            patterns = patterns,
            onDismiss = { showBatch = false },
            onGenerateWeekly = { start, end, pattern, report ->
                viewModel.batchGenerate(start, end, pattern) { count -> report(count) }
            },
            onGenerateRotation = { start, end, pattern, skipHolidays, report ->
                viewModel.rotationGenerate(start, end, pattern, skipHolidays) { shifts, skipped ->
                    report(shifts, skipped)
                }
            },
            onSavePattern = { pattern -> viewModel.savePattern(pattern) }
        )
    }

    // 撤销上一次批量生成的入口
    val snapshot = undoSnapshot
    if (snapshot != null) {
        Card(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("已生成 ${snapshot.count} 条排班", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "${snapshot.start} ~ ${snapshot.end}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = viewModel::undoLastGeneration) { Text("撤销") }
                TextButton(onClick = viewModel::dismissUndo) { Text("知道了") }
            }
        }
    }
    if (showEditor) {
        var name by remember { mutableStateOf(editing?.name ?: "") }
        var start by remember { mutableStateOf(if (editing?.startTime == "-") "" else editing?.startTime ?: "08:00") }
        var end by remember { mutableStateOf(if (editing?.endTime == "-") "" else editing?.endTime ?: "18:00") }
        var color by remember { mutableStateOf(editing?.color ?: PRESET_COLORS.first()) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editing == null) "新增班次类型" else "编辑班次类型") },
            text = {
                Column {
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
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "时间留空表示不计工时（如休息）",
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
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.save(
                        existing = editing,
                        name = name,
                        start = start.ifBlank { "-" },
                        end = end.ifBlank { "-" },
                        color = color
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

private fun dash(value: String) = if (value.isBlank() || value == "-") "--" else value
