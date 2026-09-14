package com.schedule.assistant.ui.alarm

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.schedule.assistant.data.db.entity.AlarmEntity

@Composable
fun AlarmScreen(viewModel: AlarmViewModel = hiltViewModel()) {
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AlarmEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("闹钟", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (alarms.isNotEmpty()) {
                TextButton(onClick = viewModel::disableAll) { Text("全部关闭") }
            }
            Button(onClick = { editing = null; showEditor = true }) { Text("＋ 新建") }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "当前版本闹钟按「时间 + 重复星期」独立触发；下一阶段会升级为跟随班次的提醒规则。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        if (alarms.isEmpty()) {
            Text(
                "还没有闹钟，点右上角新建一个",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        }

        alarms.forEach { alarm ->
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            alarm.timeText(),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(alarm.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            repeatLabel(alarm.repeatDays),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = alarm.enabled,
                        onCheckedChange = { viewModel.toggle(alarm, it) }
                    )
                    Spacer(Modifier.size(4.dp))
                    OutlinedButton(onClick = { editing = alarm; showEditor = true }) { Text("编辑") }
                }
            }
        }
    }

    if (showEditor) {
        var name by remember { mutableStateOf(editing?.name ?: "") }
        var time by remember { mutableStateOf(editing?.timeText() ?: "07:30") }
        var days by remember { mutableStateOf(editing?.repeatDays ?: 0) }
        var vibrate by remember { mutableStateOf(editing?.vibrate ?: true) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editing == null) "新建闹钟" else "编辑闹钟") },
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
                        // 位图：周一 = 2 … 周日 = 1（与原版本一致）
                        listOf("一" to 2, "二" to 4, "三" to 8, "四" to 16, "五" to 32, "六" to 64, "日" to 1)
                            .forEach { (label, bit) ->
                                val on = days and bit != 0
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .padding(1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OutlinedButton(
                                        onClick = { days = if (on) days and bit.inv() else days or bit },
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                    ) {
                                        Text(label, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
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
                TextButton(onClick = {
                    viewModel.save(editing, name, time, days, vibrate)
                    showEditor = false
                }) { Text("保存") }
            },
            dismissButton = {
                Row {
                    if (editing != null) {
                        TextButton(onClick = {
                            editing?.let(viewModel::delete)
                            showEditor = false
                        }) { Text("删除") }
                    }
                    TextButton(onClick = { showEditor = false }) { Text("取消") }
                }
            }
        )
    }
}

private fun repeatLabel(repeatDays: Int): String {
    if (repeatDays == 0) return "仅响一次"
    if (repeatDays == 127) return "每天"
    val names = listOf(
        1 to "日", 2 to "一", 4 to "二", 8 to "三", 16 to "四", 32 to "五", 64 to "六"
    ).filter { repeatDays and it.first != 0 }.map { it.second }
    return "周" + names.joinToString("、")
}
