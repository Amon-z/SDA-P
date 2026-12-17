package com.schedule.assistant.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.schedule.assistant.service.ReminderCoordinator
import com.schedule.assistant.widget.WeeklyScheduleWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 开机、日期/时间变更、时区变更、应用更新后重排提醒并刷新小组件。
 * 系统在重启后会清空所有 AlarmManager 闹钟，必须重新写入，否则提醒会静默失效。
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var coordinator: ReminderCoordinator

    @Inject
    lateinit var widgetUpdater: WeeklyScheduleWidgetUpdater

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val handled = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ACTION_EXACT_ALARM_PERMISSION_CHANGED
        )
        if (action !in handled) return

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // 两个任务彼此独立：任一失败都不能阻断另一项，goAsync 也必须在最后结束。
                runCatching { coordinator.rescheduleNow() }
                    .exceptionOrNull()
                    ?.let { Log.w(TAG, "重排班次提醒失败", it) }
                runCatching { widgetUpdater.updateAll() }
                    .exceptionOrNull()
                    ?.let { Log.w(TAG, "刷新本周排班小组件失败", it) }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
        const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }
}
