package com.schedule.assistant.ui.shifttype

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.CyclePlan
import com.schedule.assistant.domain.CycleScheduler
import java.time.LocalDate

/**
 * 周期排班面板：**周期优先**。
 *
 * 定义"每 N 天一轮、每天一个班次（或休息）"，从周期起点开始一天天铺到日历上。
 * 周末与法定节假日自动休息；周期里的班次要"权重更高"才能在休息日照常上班
 * （权重在「班次类型」里设置）。
 */
@Composable
fun CycleScheduleDialog(
    types: List<ShiftTypeEntity>,
    patterns: List<RotationPatternEntity>,
    restDaysOn: Boolean,
    restWeight: Int,
    onDismiss: () -> Unit,
    onToggleRestDays: (Boolean) -> Unit,
    onChangeRestWeight: (Int) -> Unit,
    onGenerate: (
        start: LocalDate,
        end: LocalDate,
        sequence: List<Long?>,
        anchor: LocalDate,
        report: (CyclePlan) -> Unit
    ) -> Unit,
    onSavePattern: (RotationPatternEntity) -> Unit,
    onDeletePattern: (RotationPatternEntity) -> Unit
) {
    val today = remember { LocalDate.now() }
    val workTypes = remember(types) { types.filter { CycleScheduler.isWorkType(it) } }
    val presetPatterns = remember(patterns) { patterns.filter { it.isPreset } }
    val userPatterns = remember(patterns) { patterns.filterNot { it.isPreset } }

    var startText by remember { mutableStateOf(today.toString()) }
    var endText by remember { mutableStateOf(today.plusDays(59).toString()) }
    var anchorText by remember { mutableStateOf(today.toString()) }
    var sequence by remember { mutableStateOf(listOf<Long?>(workTypes.firstOrNull()?.id)) }
    var patternName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<RotationPatternEntity?>(null) }

    val start = runCatching { LocalDate.parse(startText) }.getOrNull()
    val end = runCatching { LocalDate.parse(endText) }.getOrNull()
    val anchor = runCatching { LocalDate.parse(anchorText) }.getOrNull() ?: start ?: today
    val dayCount = if (start != null && end != null) CycleScheduler.dayCount(start, end) else 0
    val overLimit = dayCount > CycleScheduler.MAX_DAYS

    // 预览：纯计算，不入库
    val preview = remember(start, end, anchor, sequence, types, restDaysOn, restWeight) {
        if (start == null || end == null || sequence.isEmpty()) null
        else CycleScheduler.generate(start, end, anchor, sequence, types, restDaysOn, restWeight)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("周期排班") },
        text = {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .width(330.dp)
            ) {
                // ---------- 区间 ----------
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
                Row(
                    Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (dayCount == 0) "日期格式：yyyy-MM-dd"
                        else "共 $dayCount 天（上限 ${CycleScheduler.MAX_DAYS} 天）",
                        fontSize = 11.sp,
                        color = if (overLimit) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            startText = today.toString()
                            endText = today.plusDays(89).toString()
                            message = null
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Text("3 个月", fontSize = 11.sp) }
                }

                Spacer(Modifier.height(12.dp))

                // ---------- 周期 ----------
                Text("周期", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    "每 N 天一轮，每天一个班次（或休息）；点方块切换到下一个",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))

                // 内置班制：快捷标签，只能套用，不能删除
                if (presetPatterns.isNotEmpty()) {
                    Text("内置班制", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        presetPatterns.forEach { pattern ->
                            OutlinedButton(
                                onClick = {
                                    sequence = pattern.sequence
                                    anchorText = startText
                                    message = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text(
                                    pattern.name,
                                    fontSize = 11.sp,
                                    fontWeight = if (sequence == pattern.sequence) FontWeight.Bold
                                    else FontWeight.Normal
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                // 用户模板：显示周期摘要，可套用或删除
                Text("我的模板", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                if (userPatterns.isEmpty()) {
                    Text(
                        "暂无自定义模板，可在下方保存当前周期。",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    userPatterns.forEach { pattern ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    pattern.name,
                                    fontSize = 12.sp,
                                    fontWeight = if (sequence == pattern.sequence) FontWeight.Bold
                                    else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${pattern.cycleLength} 天 · ${CycleScheduler.describe(pattern.sequence, types)}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = {
                                    sequence = pattern.sequence
                                    anchorText = startText
                                    message = null
                                },
                                contentPadding = PaddingValues(horizontal = 7.dp)
                            ) { Text("使用", fontSize = 11.sp) }
                            TextButton(
                                onClick = { pendingDelete = pattern },
                                contentPadding = PaddingValues(horizontal = 7.dp)
                            ) {
                                Text(
                                    "删除",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))

                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    sequence.forEachIndexed { index, id ->
                        val type = id?.let { tid -> workTypes.firstOrNull { it.id == tid } }
                        CycleSlot(
                            label = type?.name?.take(2) ?: "休",
                            color = type?.let { Color(it.color) },
                            onClick = {
                                val options = listOf<Long?>(null) + workTypes.map { it.id }
                                val current = options.indexOfFirst { it == sequence[index] }
                                sequence = sequence.toMutableList().also {
                                    it[index] = options[(current + 1) % options.size]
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
                        onClick = {
                            sequence = sequence + listOf<Long?>(workTypes.firstOrNull()?.id)
                            message = null
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Text("＋ 加一天", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            if (sequence.isNotEmpty()) sequence = sequence.dropLast(1)
                            message = null
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Text("－ 减一天", fontSize = 11.sp) }
                    Text(
                        "周期 ${sequence.size} 天",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                Text(
                    "周期内容：" + CycleScheduler.describe(sequence, types),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                val usedTypes = sequence.filterNotNull().distinct()
                    .mapNotNull { id -> workTypes.firstOrNull { it.id == id } }
                if (usedTypes.isNotEmpty()) {
                    Text(
                        "权重：" + usedTypes.joinToString("、") { "${it.name} ${it.weight}" } +
                            "（在「班次类型」里改）",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

                Spacer(Modifier.height(10.dp))

                // ---------- 休息日 ----------
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("周末与法定节假日休息", fontSize = 13.sp)
                        Text(
                            "调休上班日不算；班次权重要高于休息日权重才会照常上班",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = restDaysOn,
                        onCheckedChange = { onToggleRestDays(it); message = null }
                    )
                }
                if (restDaysOn) {
                    Row(
                        Modifier.padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("休息日权重", fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Stepper(
                            value = restWeight,
                            onMinus = { onChangeRestWeight(restWeight - 1); message = null },
                            onPlus = { onChangeRestWeight(restWeight + 1); message = null }
                        )
                    }
                }

                // ---------- 预览 ----------
                if (preview != null && sequence.isNotEmpty() && dayCount in 1..CycleScheduler.MAX_DAYS) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "预览：上班 ${preview.workDays} 天、休息 ${preview.restDays} 天" +
                            if (preview.workedOnRestDays > 0)
                                "（其中 ${preview.workedOnRestDays} 天是周末/节假日照常上班）" else "",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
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
                            when {
                                patternName.isBlank() -> message = "请先填写模板名称"
                                sequence.isEmpty() -> message = "周期不能为空"
                                else -> {
                                    onSavePattern(
                                        RotationPatternEntity(
                                            name = patternName.trim(),
                                            sequence = sequence,
                                            anchorDate = anchorText,
                                            skipHolidays = false,
                                            isPreset = false
                                        )
                                    )
                                    message = "已保存模板「${patternName.trim()}」"
                                    patternName = ""
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) { Text("保存", fontSize = 12.sp) }
                }

                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    start == null || end == null -> message = "日期格式不对，请用 yyyy-MM-dd"
                    end.isBefore(start) -> message = "结束日期不能早于开始日期"
                    overLimit -> message = "一次最多排 ${CycleScheduler.MAX_DAYS} 天，请缩小范围"
                    sequence.isEmpty() -> message = "请先设置周期，至少留 1 天"
                    else -> onGenerate(start, end, sequence, anchor) { plan ->
                        message = if (plan.shifts.isEmpty()) {
                            "未生成（区间无效或超过上限）"
                        } else {
                            "已铺排 ${plan.workDays} 天上班、${plan.restDays} 天休息"
                        }
                        done = plan.shifts.isNotEmpty()
                    }
                }
            }) { Text(if (done) "完成" else "铺排") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )

    pendingDelete?.let { pattern ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除模板") },
            text = {
                Text("确定删除模板「${pattern.name}」吗？只删除模板，不会影响日历中已经铺排的班次。")
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePattern(pattern)
                    pendingDelete = null
                    message = "已删除模板「${pattern.name}」"
                }) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun CycleSlot(label: String, color: Color?, onClick: () -> Unit) {
    val background = color?.copy(alpha = 0.22f) ?: MaterialTheme.colorScheme.surfaceVariant
    Box(
        Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .border(1.dp, color ?: MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Stepper(value: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton("−", onMinus)
        Text(
            "$value",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        StepButton("＋", onPlus)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 14.sp) }
}
