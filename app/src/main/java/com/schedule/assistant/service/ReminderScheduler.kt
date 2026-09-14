package com.schedule.assistant.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.AlarmManagerCompat
import com.schedule.assistant.data.prefs.ScheduledReminderStore
import com.schedule.assistant.domain.ReminderOccurrence
import com.schedule.assistant.receiver.ReminderReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 把「将要发生的提醒」写进系统闹钟。
 *
 * 关键实现约定（原版本的缺陷就出在这里）：注册与取消必须使用完全相同的 Intent（同样的 action）
 * 与同样的 requestCode，否则 AlarmManager 认为是两个不同的 PendingIntent，取消不掉，留下幽灵提醒。
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scheduledStore: ScheduledReminderStore
) {
    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    /** Android 12+ 是否已授予"精确闹钟"权限 */
    fun canScheduleExact(): Boolean {
        val am = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    /**
     * 用新的提醒计划整体替换系统里已有的提醒：先取消上一批，再写入这一批，避免残留。
     */
    suspend fun reschedule(occurrences: List<ReminderOccurrence>) {
        val am = alarmManager ?: return
        cancelAll()

        val codes = mutableSetOf<String>()
        occurrences.forEach { occurrence ->
            val requestCode = requestCodeOf(occurrence)
            val pendingIntent = pendingIntentFor(occurrence, requestCode)
            try {
                if (canScheduleExact()) {
                    AlarmManagerCompat.setExactAndAllowWhileIdle(
                        am, AlarmManager.RTC_WAKEUP, occurrence.triggerAtMillis, pendingIntent
                    )
                } else {
                    // 未授予精确闹钟权限时降级为非精确提醒（可能偏差几分钟），但不会漏
                    am.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, occurrence.triggerAtMillis, pendingIntent
                    )
                }
                codes += requestCode.toString()
            } catch (e: SecurityException) {
                // 权限被撤销等异常：跳过这一条，不影响其它提醒
            }
        }
        scheduledStore.save(codes)
    }

    /** 取消所有已排定的提醒 */
    suspend fun cancelAll() {
        val am = alarmManager ?: return
        scheduledStore.currentCodes().forEach { code ->
            val requestCode = code.toIntOrNull() ?: return@forEach
            val intent = Intent(context, ReminderReceiver::class.java)
                .setAction(ReminderReceiver.ACTION_SHIFT_REMINDER)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                am.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
        scheduledStore.save(emptySet())
    }

    private fun pendingIntentFor(occurrence: ReminderOccurrence, requestCode: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_SHIFT_REMINDER)
            .putExtra(ReminderReceiver.EXTRA_TYPE_NAME, occurrence.shiftTypeName)
            .putExtra(ReminderReceiver.EXTRA_SHIFT_START, occurrence.shiftStartTime)
            .putExtra(ReminderReceiver.EXTRA_LEAD_MINUTES, occurrence.leadMinutes)
            .putExtra(ReminderReceiver.EXTRA_REQUEST_CODE, requestCode)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        /**
         * 由「日期 + 班次类型」推导出稳定的 requestCode：同一条提醒在注册与取消时
         * 必然得到同一个值，这正是取消能生效的前提。
         */
        fun requestCodeOf(occurrence: ReminderOccurrence): Int = requestCodeOf(occurrence.shiftId)

        /**
         * 用排班记录的主键作为 requestCode：同一条排班每次计算都得到同一个值，
         * 而一天多条排班之间天然不会冲突（这正是 P2 放开"一天多条"后必须的）。
         */
        fun requestCodeOf(shiftId: Long): Int = (shiftId and 0x7FFFFFFF).toInt()
    }
}
