package com.schedule.assistant.ui.profile

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.schedule.assistant.BuildConfig
import com.schedule.assistant.data.prefs.AppSettings
import java.io.File

@Composable
fun ProfileScreen(
    settings: AppSettings,
    onThemeChange: (Int) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onShowCalendarTabChange: (Boolean) -> Unit,
    onShowShiftTypesTabChange: (Boolean) -> Unit,
    onShowRemindersTabChange: (Boolean) -> Unit,
    onShowStatsTabChange: (Boolean) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    var confirmClear by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val dynamicColorSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val message by viewModel.message.collectAsStateWithLifecycle()
    val syncSettings by viewModel.syncSettings.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    // 选择备份文件（走系统文件选择器，不需要存储权限）
    val pickBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val tmp = File(context.cacheDir, "restore.json")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                viewModel.restoreBackup(tmp)
            }.onFailure { /* 读取失败时忽略，界面无变化 */ }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Text("我的", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        // ---- 主题 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("主题", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色").forEach { (mode, label) ->
                        val selected = settings.themeMode == mode
                        OutlinedButton(
                            onClick = { onThemeChange(mode) },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primary
                                else Color.Transparent,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Text(
                                label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("动态取色", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (dynamicColorSupported) {
                                "使用系统壁纸配色；关闭后使用默认主题色"
                            } else {
                                "需要 Android 12 及以上，当前使用默认主题色"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.dynamicColorEnabled && dynamicColorSupported,
                        onCheckedChange = onDynamicColorChange,
                        enabled = dynamicColorSupported
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 底部导航栏显示项 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("底部导航栏", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "选择要在底栏显示的页面；“我的”始终显示，不能隐藏。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                NavVisibilityRow(
                    label = "显示日历",
                    checked = settings.showCalendarTab,
                    onCheckedChange = onShowCalendarTabChange
                )
                NavVisibilityRow(
                    label = "显示班次",
                    checked = settings.showShiftTypesTab,
                    onCheckedChange = onShowShiftTypesTabChange
                )
                NavVisibilityRow(
                    label = "显示提醒",
                    checked = settings.showRemindersTab,
                    onCheckedChange = onShowRemindersTabChange
                )
                NavVisibilityRow(
                    label = "显示统计",
                    checked = settings.showStatsTab,
                    onCheckedChange = onShowStatsTabChange
                )
                Text(
                    "隐藏“提醒”只会隐藏入口，不会关闭已经设置的班次提醒。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 备份与恢复 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("备份与恢复", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "备份包含班次类型、排班、闹钟、提醒规则与轮班模板；恢复会覆盖当前全部数据（失败自动回滚）。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::exportBackup, modifier = Modifier.weight(1f)) {
                        Text("导出备份", fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { pickBackup.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("恢复备份", fontSize = 13.sp)
                    }
                }
                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 云盘 / NAS 同步（P6）----
        SyncCard(
            settings = syncSettings,
            message = syncMessage,
            onSave = viewModel::saveSyncSettings,
            onTest = viewModel::testSyncConnection,
            onSyncNow = viewModel::syncNow
        )

        Spacer(Modifier.height(12.dp))

        // ---- 数据管理 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("数据", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("清除全部排班", fontSize = 14.sp)
                        Text(
                            "只删除排班记录，班次类型与闹钟保留",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { confirmClear = true }) { Text("清除") }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 关于 ----
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("关于", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                InfoRow("版本", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow("技术栈", "Kotlin 2.4 · Compose 1.11 · Hilt · Room 2.8")
                InfoRow("架构", "MVVM 三层：UI → domain → data")
                InfoRow("数据库", "Room (schedule_assistant_v2)")
                Spacer(Modifier.height(6.dp))
                Text(
                    "提醒已接入系统闹钟：给班次类型设好提前量，排完班就会自动提醒；" +
                        "班表一改，提醒跟着重排，重启手机后也会自动恢复。" +
                        "旧版本（1.2.x）的数据不会自动迁移到新数据库。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清除全部排班") },
            text = { Text("将删除所有已排班的记录，且不可撤销。确定继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllShifts()
                    confirmClear = false
                }) { Text("确定清除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun NavVisibilityRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(0.35f))
        Text(
            value,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.65f)
        )
    }
}
