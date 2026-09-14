package com.schedule.assistant.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schedule.assistant.sync.SyncSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 云盘 / NAS 同步设置（WebDAV）。
 * 本地始终是真源，远端只是副本；冲突按更新时间合并，同时间的冲突保留双方副本。
 */
@Composable
fun SyncCard(
    settings: SyncSettings,
    message: String?,
    onSave: (Boolean, String, String, String, String, Boolean) -> Unit,
    onTest: () -> Unit,
    onSyncNow: () -> Unit
) {
    var enabled by remember { mutableStateOf(settings.enabled) }
    var url by remember { mutableStateOf(settings.serverUrl) }
    var user by remember { mutableStateOf(settings.username) }
    var password by remember { mutableStateOf(settings.password) }
    var path by remember { mutableStateOf(settings.remotePath) }
    var autoSync by remember { mutableStateOf(settings.autoSyncEnabled) }

    // 设置从存储加载完成后同步到输入框（只在首次或外部变化时刷新）
    LaunchedEffect(settings) {
        enabled = settings.enabled
        url = settings.serverUrl
        user = settings.username
        password = settings.password
        path = settings.remotePath
        autoSync = settings.autoSyncEnabled
    }

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("云盘 / NAS 同步", fontWeight = FontWeight.Bold)
                    Text(
                        "用 WebDAV 同步到坚果云、Nextcloud 或自己的 NAS；本地数据始终是主副本",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            if (enabled) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("服务器地址") },
                    placeholder = { Text("https://dav.jianguoyun.com/dav/") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it },
                        label = { Text("账号") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("应用密码") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("远端文件路径") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "坚果云请使用「应用密码」而不是登录密码；目录不存在会自动创建",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (url.startsWith("http://")) {
                    Text(
                        "⚠️ 当前使用 http://，账号密码是明文传输；局域网外建议改用 https://",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("定时自动同步", fontSize = 13.sp)
                        Text(
                            "每 6 小时在后台同步一次",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = autoSync, onCheckedChange = { autoSync = it })
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSave(enabled, url, user, password, path, autoSync) },
                        modifier = Modifier.weight(1f)
                    ) { Text("保存配置", fontSize = 13.sp) }
                    OutlinedButton(onClick = onTest, modifier = Modifier.weight(1f)) {
                        Text("测试连接", fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSyncNow,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("立即同步", fontSize = 13.sp) }
            }

            val status = message ?: settings.lastSyncMessage
            if (!status.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    buildString {
                        if (settings.lastSyncAt > 0) {
                            append("上次同步 ")
                            append(
                                SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                                    .format(Date(settings.lastSyncAt))
                            )
                            append("：")
                        }
                        append(status)
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
