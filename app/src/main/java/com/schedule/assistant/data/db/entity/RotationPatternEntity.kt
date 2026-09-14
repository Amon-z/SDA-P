package com.schedule.assistant.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * 轮班模板：用"周期序列 + 起始锚点"描述真实班制。
 *
 * 例：白白夜夜休休 → sequence = [早班, 早班, 夜班, 夜班, 休息, 休息]，周期 6 天。
 * 排班时只要给出区间，就能按周期一天天推下去——这才是"一键铺满三个月"的正确做法。
 */
@Entity(tableName = "rotation_patterns")
@Serializable
data class RotationPatternEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** 周期内每天对应的班次类型 id；null 表示该天不排班 */
    val sequence: List<Long?> = emptyList(),
    /** 周期第 1 天对应的日期（yyyy-MM-dd） */
    val anchorDate: String,
    /** 法定节假日是否跳过（调休上班日不跳过） */
    val skipHolidays: Boolean = false,
    /** 是否内置预设（内置的不允许删除） */
    val isPreset: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val cycleLength: Int get() = sequence.size
}
