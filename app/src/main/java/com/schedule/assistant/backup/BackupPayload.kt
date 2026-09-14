package com.schedule.assistant.backup

import com.schedule.assistant.data.db.entity.AlarmEntity
import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import kotlinx.serialization.Serializable

/**
 * 备份文件结构（JSON）。
 *
 * 带 formatVersion：将来数据结构变化时可以据此做兼容处理，
 * 而不是直接报"格式不正确"。
 */
@Serializable
data class BackupPayload(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val appVersion: String = "",
    val exportedAt: String = "",
    val shiftTypes: List<ShiftTypeEntity> = emptyList(),
    val shifts: List<ShiftEntity> = emptyList(),
    val alarms: List<AlarmEntity> = emptyList(),
    val reminderRules: List<ReminderRuleEntity> = emptyList(),
    val rotationPatterns: List<RotationPatternEntity> = emptyList()
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}

/** 恢复结果 */
data class RestoreResult(
    val success: Boolean,
    val message: String,
    val shiftCount: Int = 0
)
