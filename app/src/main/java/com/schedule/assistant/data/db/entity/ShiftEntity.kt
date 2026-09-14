package com.schedule.assistant.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一次排班：某天 + 某个班次类型 + 具体起止时间 + 备注。
 * 当前版本一天一条（后续 P2 会放开为一天多条）。
 */
@Entity(
    tableName = "shifts",
    indices = [Index(value = ["date"], unique = true)]
)
data class ShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** yyyy-MM-dd */
    val date: String,
    val shiftTypeId: Long,
    val startTime: String = "-",
    val endTime: String = "-",
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
