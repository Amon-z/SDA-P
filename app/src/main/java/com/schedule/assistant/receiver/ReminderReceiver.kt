package com.schedule.assistant.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.schedule.assistant.MainActivity
import com.schedule.assistant.R
import com.schedule.assistant.domain.ReminderLeadTime

/**
 * 班次提醒的接收器：到点时弹通知，内容形如「早班 08:00 开始 · 还有 60 分钟」。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SHIFT_REMINDER) return

        val typeName = intent.getStringExtra(EXTRA_TYPE_NAME) ?: "班次"
        val startTime = intent.getStringExtra(EXTRA_SHIFT_START).orEmpty()
        val leadMinutes = intent.getIntExtra(EXTRA_LEAD_MINUTES, 0)
        val requestCode = intent.getIntExtra(EXTRA_REQUEST_CODE, 0)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(R.string.reminder_notification_title)
        val text = if (leadMinutes > 0) {
            context.getString(
                R.string.reminder_notification_text,
                typeName,
                startTime,
                ReminderLeadTime.format(leadMinutes)
            )
        } else {
            context.getString(R.string.reminder_notification_text_now, typeName, startTime)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        } catch (e: SecurityException) {
            // 未授予通知权限时忽略（界面会提示用户开启）
        }
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = CHANNEL_DESC }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_SHIFT_REMINDER = "com.schedule.assistant.action.SHIFT_REMINDER"
        const val EXTRA_TYPE_NAME = "type_name"
        const val EXTRA_SHIFT_START = "shift_start"
        const val EXTRA_LEAD_MINUTES = "lead_minutes"
        const val EXTRA_REQUEST_CODE = "request_code"

        const val CHANNEL_ID = "shift_reminder"
        const val CHANNEL_NAME = "班次提醒"
        const val CHANNEL_DESC = "按排班提前提醒上班时间"
    }
}
