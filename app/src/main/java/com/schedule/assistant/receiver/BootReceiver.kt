package com.schedule.assistant.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.schedule.assistant.service.ReminderCoordinator
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 开机、时间变更、时区变更、应用更新后重排提醒。
 * 系统在重启后会清空所有 AlarmManager 闹钟，必须重新写入，否则提醒会静默失效。
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var coordinator: ReminderCoordinator

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val handled = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
        if (action !in handled) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                coordinator.rescheduleNow()
            } finally {
                pending.finish()
            }
        }
    }
}
