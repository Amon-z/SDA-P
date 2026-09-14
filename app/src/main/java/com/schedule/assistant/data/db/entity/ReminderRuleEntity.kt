package com.schedule.assistant.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * 提醒规则：绑定到某个**班次类型**，而不是绑定到星期。
 * 例：早班 → 提前 60 分钟；夜班 → 提前 90 分钟；休息 → 不提醒。
 *
 * 这是 P1「提醒闭环」的核心表：班表一变，提醒自动跟着变。
 */
@Entity(
    tableName = "reminder_rules",
    indices = [Index(value = ["shiftTypeId"], unique = true)]
)
@Serializable
data class ReminderRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 绑定的班次类型 */
    val shiftTypeId: Long,
    /** 提前多少分钟提醒 */
    val leadMinutes: Int = 60,
    val enabled: Boolean = true,
    val vibrate: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)
