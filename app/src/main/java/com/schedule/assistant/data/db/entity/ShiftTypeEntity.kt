package com.schedule.assistant.data.db.entity

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * 班次类型：日历颜色、默认起止时间都来自这里。
 * 内置的默认类型不允许删除（isDefault = true）。
 */
@Entity(tableName = "shift_types")
@Serializable
data class ShiftTypeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** "HH:mm" 或 "-"（不计工时，如休息） */
    val startTime: String = "-",
    val endTime: String = "-",
    /** ARGB 颜色 */
    val color: Int = 0xFF2196F3.toInt(),
    /**
     * 权重：和休息日撞在同一天时，谁的权重大谁生效。
     * 默认 2 > 休息日默认 1，也就是默认排班盖过周末/节假日。
     */
    @ColumnInfo(defaultValue = "2")
    val weight: Int = DEFAULT_WEIGHT,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_WEIGHT = 2
        const val MAX_WEIGHT = 9
        fun clampWeight(value: Int): Int = value.coerceIn(0, MAX_WEIGHT)
    }
}
