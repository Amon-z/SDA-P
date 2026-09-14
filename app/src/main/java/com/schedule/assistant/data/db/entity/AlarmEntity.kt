package com.schedule.assistant.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * 闹钟：目前是独立的（按星期重复），P1 会升级为「跟随班次」的提醒规则。
 * timeMinutes = 小时 * 60 + 分钟，便于排序与比较。
 */
@Entity(tableName = "alarms")
@Serializable
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val timeMinutes: Int,
    val enabled: Boolean = true,
    /** 位图：周日 = 1、周一 = 2 … 周六 = 64；0 表示仅响一次 */
    val repeatDays: Int = 0,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 5,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val hour: Int get() = timeMinutes / 60
    val minute: Int get() = timeMinutes % 60

    /** 展示用时间文本，如 07:30 */
    fun timeText(): String = "%02d:%02d".format(hour, minute)
}
