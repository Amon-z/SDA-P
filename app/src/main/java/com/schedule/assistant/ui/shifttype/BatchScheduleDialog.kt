package com.schedule.assistant.ui.shifttype

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.BatchScheduler
import com.schedule.assistant.domain.RotationScheduler
import java.time.LocalDate

private val WEEKDAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

/**
 * 一键排班（P3 升级版）：
 * - **周模板**：周一到周日各选一个班次类型（原功能）
 * - **轮班周期**：选内置班制或自定义周期序列 + 锚点日期，按周期一天天推下去
 *
 * 两种模式都支持最长约 3 个月，生成时整段覆盖。
 */
@Composable
fun BatchScheduleDialog(
    types: List<ShiftTypeEntity>,
    patterns: List<RotationPatternEntity>,
    onDismiss: () -> Unit,
    onGenerateWeekly: (
        start: LocalDate, end: LocalDate, weekly: List<Long?>, report: (Int) -> Unit
    ) -> Unit,
    onGenerateRotation: (
        start: LocalDate, end: LocalDate, pattern: RotationPatternEntity,
        skipHolidays: Boolean, report: (shifts: Int, skipped: Int) -> Unit
    ) -> Unit,
    onSavePattern: (RotationPatternEntity) -> Unit
) {
    val today = remember { LocalDate.now() }
    var modeRotation by remember { mutableStateOf(false) }
    var startText by remember { mutableStateOf(today.toString()) }
    var endText by remember { mutableStateOf(today.plusDays(59).toString()) }
    var weekly by remember { mutableStateOf(listOf<Long?>(null, null, null, null, null, null, null)) }
    var sequence by remember { mutableStateOf(listOf<Long?>()) }
    var anchorText by remember { mutableStateOf(today.toString()) }
    var skipHolidays by remember { mutableStateOf(false) }
    var patternName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }

    val start = runCatching { LocalDate.parse(startText) }.getOrNull()
    val end = runCatching { LocalDate.parse(endText) }.getOrNull()
    val dayCount = if (start != null && end != null) RotationScheduler.dayCount(start, end) else 0
    val overLimit = dayCount > RotationScheduler.MAX_DAYS

    // 轮班周期预览（纯计算，不入库）
    val rotationPreview = remember(start, end, sequence, anchorText, skipHolidays, types) {
        if (start == null || end == null || sequence.isEmpty()) null
        else RotationScheduler.generate(
            start = start,
            end = end,
            pattern = RotationPatternEntity(name = "", sequence = sequence, anchorDate = anchorText),
            types = types,
            skipHolidays = skipHolidays
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("一键排班") },
        text = {
            Column(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .width(330.dp)
            ) {
                // ---- 模式切换 ----
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { modeRotation = false; message = null },
                        modifier = Modifier.weight(1f)
                    ) { Text("周模板", fontWeight = if (!modeRotation) FontWeight.Bold else FontWeight.Normal) }
                    OutlinedButton(
                        onClick = { modeRotation = true; message = null },
                        modifier = Modifier.weight(1f)
                    ) { Text("轮班周期", fontWeight = if (modeRotation) FontWeight.Bold else FontWeight.Normal) }
                }

                Spacer(Modifier.height(10.dp))

                // ---- 日期区间 ----
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it; message = null },
                        label = { Text("开始 yyyy-MM-dd") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it; message = null },
                        label = { Text("结束 yyyy-MM-dd") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = if (dayCount == 0) "日期格式：yyyy-MM-dd"
                    else "共 $dayCount 天（上限 ${RotationScheduler.MAX_DAYS} 天）",
                    fontSize = 11.sp,
                    color = if (overLimit) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(Modifier.height(12.dp))

                if (!modeRotation) {
                    // ================= 周模板 =================
                    Text("每周排班模板", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "不选表示这一天不排班；生成会覆盖区间内已有排班",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    WEEKDAY_NAMES.forEachIndexed { index, name ->
                        WeekdayRow(
                            name = name,
                            types = types,
                            selected = weekly[index],
                            onSelect = { id: Long? ->
                                weekly = weekly.toMutableList().also { it[index] = id }
                                message = null
                            }
                        )
                    }
                } else {
                    // ================= 轮班周期 =================
                    Text("班制预设", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        if (patterns.isEmpty()) {
                            Text(
                                "暂无预设（可在下方自定义序列）",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        patterns.forEach { pattern ->
                            OutlinedButton(
                                onClick = {
                                    sequence = pattern.sequence
                                    anchorText = startText
                                    skipHolidays = pattern.skipHolidays
                                    message = null
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                            ) {
                                Text(
                                    pattern.name,
                                    fontSize = 11.sp,
                                    fontWeight = if (sequence == pattern.sequence) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("周期序列（点击方块切换班次）", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        sequence.forEachIndexed { index, id ->
                            SequenceSlot(
                                label = typeLabel(id, types),
                                onClick = {
                                    sequence = sequence.toMutableList().also { list ->
                                        val options = listOf<Long?>(null) + types.map { it.id }
                                        val current = options.indexOfFirst { it == list[index] }
                                        list[index] = options[(current + 1) % options.size]
                                    }
                                    message = null
                                }
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { sequence = sequence + listOf<Long?>(null); message = null },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                        ) { Text("＋ 加一天", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = { if (sequence.isNotEmpty()) sequence = sequence.dropLast(1); message = null },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                        ) { Text("－ 减一天", fontSize = 11.sp) }
                        Text(
                            "周期 ${sequence.size} 天",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = anchorText,
                        onValueChange = { anchorText = it; message = null },
                        label = { Text("周期起点 yyyy-MM-dd") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "「周期起点」是周期第 1 天对应的日期，改它可以整体平移排班",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("跳过法定节假日", fontSize = 13.sp)
                            Text(
                                "放假当天不排班（调休上班日仍然排）",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = skipHolidays, onCheckedChange = { skipHolidays = it; message = null })
                    }

                    if (rotationPreview != null && sequence.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "预览：将生成 ${rotationPreview.shifts.size} 条排班" +
                                if (rotationPreview.skippedHolidays > 0)
                                    "，跳过 ${rotationPreview.skippedHolidays} 个法定节假日" else "",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            RotationScheduler.describe(sequence, types),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = patternName,
                            onValueChange = { patternName = it },
                            label = { Text("另存为模板") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                if (patternName.isBlank()) {
                                    message = "请先填写模板名称"
                                } else if (sequence.isEmpty()) {
                                    message = "周期序列不能为空"
                                } else {
                                    onSavePattern(
                                        RotationPatternEntity(
                                            name = patternName.trim(),
                                            sequence = sequence,
                                            anchorDate = anchorText,
                                            skipHolidays = skipHolidays,
                                            isPreset = false
                                        )
                                    )
                                    message = "已保存模板「${patternName.trim()}」"
                                    patternName = ""
                                }
                            },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                        ) { Text("保存", fontSize = 12.sp) }
                    }
                }

                if (message != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(message!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    start == null || end == null -> message = "日期格式不对，请用 yyyy-MM-dd"
                    end.isBefore(start) -> message = "结束日期不能早于开始日期"
                    overLimit -> message = "一次最多排 ${RotationScheduler.MAX_DAYS} 天，请缩小范围"
                    !modeRotation -> {
                        if (weekly.count { it != null } == 0) {
                            message = "请至少给一天选择班次类型"
                        } else {
                            onGenerateWeekly(start, end, weekly) { count ->
                                message = if (count > 0) "已生成 $count 天排班" else "未生成"
                                done = count > 0
                            }
                        }
                    }
                    else -> {
                        if (sequence.isEmpty()) {
                            message = "请先设置周期序列"
                        } else {
                            onGenerateRotation(
                                start, end,
                                RotationPatternEntity(
                                    name = "临时模板", sequence = sequence,
                                    anchorDate = anchorText, skipHolidays = skipHolidays
                                ),
                                skipHolidays
                            ) { shifts, skipped ->
                                message = "已生成 $shifts 条排班" +
                                    if (skipped > 0) "，跳过 $skipped 个节假日" else ""
                                done = shifts > 0
                            }
                        }
                    }
                }
            }) { Text(if (done) "完成" else "生成") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun WeekdayRow(
    name: String,
    types: List<ShiftTypeEntity>,
    selected: Long?,
    onSelect: (Long?) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(name, fontSize = 12.sp, modifier = Modifier.width(38.dp))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            OutlinedButton(
                onClick = { onSelect(null) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
            ) { Text("不排", fontSize = 11.sp, fontWeight = if (selected == null) FontWeight.Bold else FontWeight.Normal) }
            types.forEach { type ->
                Spacer(Modifier.width(4.dp))
                OutlinedButton(
                    onClick = { onSelect(type.id) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                ) {
                    Text(
                        type.name,
                        fontSize = 11.sp,
                        fontWeight = if (selected == type.id) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun SequenceSlot(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        modifier = Modifier.size(46.dp)
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

private fun typeLabel(id: Long?, types: List<ShiftTypeEntity>): String {
    if (id == null) return "·"
    val name = types.firstOrNull { it.id == id }?.name ?: "?"
    return name.take(2)
}
