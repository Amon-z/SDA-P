package com.schedule.assistant.core

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * 精确闹钟（Android 12+「闹钟和提醒」）权限的统一入口。
 *
 * 跳转时携带 package URI，系统会直接打开本应用的授权页；
 * 若个别系统不支持该深层链接，则回退到本应用详情页，避免停留在找不到应用的列表页。
 */
object ExactAlarmPermission {
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return false
        return manager.canScheduleExactAlarms()
    }

    fun requestIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetailsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** 打开精确闹钟授权页；失败时自动回退到本应用详情页。 */
    fun openSettings(context: Context): Boolean =
        openSettings(context) { context.startActivity(it) }

    fun openAppDetails(context: Context): Boolean =
        tryLaunch(appDetailsIntent(context)) { context.startActivity(it) }

    internal fun openSettings(context: Context, launch: (Intent) -> Unit): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return tryLaunch(appDetailsIntent(context), launch)
        }
        // 带包名的精确闹钟授权页在部分 OEM 上可能不可解析，此时回退应用详情页。
        return tryLaunch(requestIntent(context), launch) ||
            tryLaunch(appDetailsIntent(context), launch)
    }

    fun settingsHint(): String =
        "若没有直接进入本应用，请到系统设置 → 应用 → 特殊应用权限 → 闹钟和提醒 → 排班助手 中开启（不同机型路径可能略有差异）。"

    private fun tryLaunch(intent: Intent, launch: (Intent) -> Unit): Boolean =
        try {
            launch(intent)
            true
        } catch (_: RuntimeException) {
            false
        }
}
