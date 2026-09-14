package com.schedule.assistant.ui.reminder

import android.app.AlarmManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.schedule.assistant.data.db.entity.AlarmEntity
import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity

/** 可选的提前提醒分钟数 */
private val LEAD_OPTIONS = listOf(15, 30, 60, 90, 120)

@Composable
fun ReminderScreen(viewModel: ReminderViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val types by viewModel.shiftTypes.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val upcoming by viewModel.upcoming.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val exactAllowed by viewModel.exactAlarmAllowed.collectAsStateWithLifecycle()

    var editingAlarm by remember { mutableStateOf<AlarmEntity?>(null) }
    var showAlarmEditor by remember { mutableStateOf(false) }

    // 进入页面时刷新一次（权限状态与预览都依赖运行时状态）
    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Text("提醒", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(
            "提醒跟着班次走：给班次类型设好提前量，排完班就不用再管闹钟了。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        // ---- 精确闹钟权限提示 ----
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAllowed) {
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("需要「闹钟和提醒」权限", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "Android 12 及以上要求单独授予精确闹钟权限，否则提醒可能延迟几分钟。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                        }
                    }) { Text("去授权") }
                }
            }
        }

        // ---- 提醒规则 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("提醒规则", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "按班次类型设置提前提醒时间，未开启的类型不会提醒。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                if (types.isEmpty()) {
                    Text("还没有班次类型", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                types.forEach { type ->
                    RuleRow(
                        type = type,
                        rule = rules[type.id],
                        onToggle = { enabled ->
                            val current = rules[type.id]
                            viewModel.setRule(type.id, current?.leadMinutes ?: 60, enabled)
                        },
                        onLeadChange = { minutes ->
                            viewModel.setRule(type.id, minutes, true)
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 即将提醒（把计算结果显示出来，可当验证用）----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("即将提醒", fontWeight = FontWeight.Bold)
                Text(
                    "未来 14 天内已排入系统闹钟的提醒",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                if (upcoming.isEmpty()) {
                    Text(
                        "暂时没有提醒。给班次类型开启提醒并排好班后，这里会列出每一条将要触发的提醒。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    upcoming.take(8).forEach { occurrence ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                occurrence.triggerText(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                "${occurrence.shiftTypeName} ${occurrence.shiftStartTime} · 提前 ${occurrence.leadMinutes} 分钟",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (upcoming.size > 8) {
                        Text(
                            "共 ${upcoming.size} 条",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 独立闹钟 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("独立闹钟", fontWeight = FontWeight.Bold)
                        Text(
                            "与班次无关的普通闹钟（按星期重复）",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (alarms.isNotEmpty()) {
                        TextButton(onClick = viewModel::disableAllAlarms) { Text("全部关闭") }
                    }
                    Button(onClick = { editingAlarm = null; showAlarmEditor = true }) { Text("＋ 新建") }
                }
                Spacer(Modifier.height(8.dp))
                if (alarms.isEmpty()) {
                    Text("还没有独立闹钟", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                alarms.forEach { alarm ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                alarm.timeText(),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${alarm.name} · ${repeatLabel(alarm.repeatDays)}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = alarm.enabled, onCheckedChange = { viewModel.toggleAlarm(alarm, it) })
                        Spacer(Modifier.size(4.dp))
                        OutlinedButton(onClick = { editingAlarm = alarm; showAlarmEditor = true }) { Text("编辑") }
                    }
                }
            }
        }
    }

    if (showAlarmEditor) {
        AlarmEditorDialog(
            alarm = editingAlarm,
            onDismiss = { showAlarmEditor = false },
            onSave = { name, time, days, vibrate ->
                viewModel.saveAlarm(editingAlarm, name, time, days, vibrate)
                showAlarmEditor = false
            },
            onDelete = editingAlarm?.let { alarm ->
                {
                    viewModel.deleteAlarm(alarm)
                    showAlarmEditor = false
                }
            }
        )
    }
}

@Composable
private fun RuleRow(
    type: ShiftTypeEntity,
    rule: ReminderRuleEntity?,
    onToggle: (Boolean) -> Unit,
    onLeadChange: (Int) -> Unit
) {
    val enabled = rule?.enabled == true
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(type.color))
            )
            Spacer(Modifier.size(8.dp))
            Column(Modifier.weight(1f)) {
                Text(type.name, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    if (type.startTime == "-") "不计工时" else "${type.startTime} – ${type.endTime}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        if (enabled) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LEAD_OPTIONS.forEach { minutes ->
                    val selected = rule?.leadMinutes == minutes
                    OutlinedButton(
                        onClick = { onLeadChange(minutes) },
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Text(
                            "${minutes}分",
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmEditorDialog(
    alarm: AlarmEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, time: String, days: Int, vibrate: Boolean) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(alarm?.name ?: "") }
    var time by remember { mutableStateOf(alarm?.timeText() ?: "07:30") }
    var days by remember { mutableStateOf(alarm?.repeatDays ?: 0) }
    var vibrate by remember { mutableStateOf(alarm?.vibrate ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (alarm == null) "新建闹钟" else "编辑闹钟") },
        text = {
            Column {
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("时间（HH:mm）") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("重复", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("一" to 2, "二" to 4, "三" to 8, "四" to 16, "五" to 32, "六" to 64, "日" to 1)
                        .forEach { (label, bit) ->
                            val on = days and bit != 0
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = { days = if (on) days and bit.inv() else days or bit },
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                ) {
                                    Text(
                                        label,
                                        fontSize = 12.sp,
                                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("震动", modifier = Modifier.weight(1f))
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, time, days, vibrate) }) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("删除") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

private fun repeatLabel(repeatDays: Int): String {
    if (repeatDays == 0) return "仅响一次"
    if (repeatDays == 127) return "每天"
    val names = listOf(
        1 to "日", 2 to "一", 4 to "二", 8 to "三", 16 to "四", 32 to "五", 64 to "六"
    ).filter { repeatDays and it.first != 0 }.map { it.second }
    return "周" + names.joinToString("、")
}
