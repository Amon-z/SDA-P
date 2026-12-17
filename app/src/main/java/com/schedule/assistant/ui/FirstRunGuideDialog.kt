package com.schedule.assistant.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.schedule.assistant.core.ExactAlarmPermission

/**
 * 首次启动引导：把"提醒要能响"所依赖的三件事一次说清楚。
 * 只显示一次（看过之后写进设置）。
 */
@Composable
fun FirstRunGuideDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    var exactAlarmGranted by remember { mutableStateOf(ExactAlarmPermission.canScheduleExact(context)) }

    // 从系统设置返回时重新检查：用户刚授权后，引导页上的状态应立即变为已完成。
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationGranted = hasNotificationPermission(context)
                exactAlarmGranted = ExactAlarmPermission.canScheduleExact(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notificationGranted = granted }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("开始使用前，先把提醒打通") },
        text = {
            Column {
                Text(
                    "排班助手靠系统闹钟来提醒你上下班。下面三步做完，提醒就不会漏：",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))

                GuideStep(
                    index = "1",
                    title = "允许通知",
                    desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                        "Android 13+ 需要通知权限，否则提醒会被系统静默拦截"
                    else "让提醒能弹出通知",
                    actionLabel = "去允许",
                    done = notificationGranted,
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            ExactAlarmPermission.openAppDetails(context)
                        }
                    }
                )

                Spacer(Modifier.height(12.dp))
                GuideStep(
                    index = "2",
                    title = "允许「闹钟和提醒」",
                    desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                        "Android 12+ 需要单独授予精确闹钟权限；若没直接进入本应用，请到「应用 → 特殊应用权限 → 闹钟和提醒 → 排班助手」中开启"
                    else "当前系统版本无需额外授权",
                    actionLabel = "去设置",
                    done = exactAlarmGranted,
                    onAction = {
                        ExactAlarmPermission.openSettings(context)
                    }
                )

                Spacer(Modifier.height(12.dp))
                GuideStep(
                    index = "3",
                    title = "允许后台运行（可选）",
                    desc = "国产系统可能清理后台导致提醒不响，可在电池设置里允许后台运行",
                    actionLabel = "应用设置",
                    done = false,
                    onAction = { ExactAlarmPermission.openAppDetails(context) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("我知道了") }
        }
    )
}

@Composable
private fun GuideStep(
    index: String,
    title: String,
    desc: String,
    actionLabel: String,
    done: Boolean,
    onAction: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (done) "✅" else index,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(24.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onAction) { Text(actionLabel, fontSize = 12.sp) }
    }
}

private fun hasNotificationPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else true
