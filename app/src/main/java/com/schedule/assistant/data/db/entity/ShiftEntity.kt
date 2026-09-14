package com.schedule.assistant.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * 一次排班：某天 + 某个班次类型 + 具体起止时间 + 备注。
 *
 * P2 起支持**一天多条**（例如"早班 + 夜班连上"）：
 * date 上只保留普通索引（不再是唯一索引），同一天的记录由主键 id 区分。
 */
@Entity(
    tableName = "shifts",
    indices = [Index(value = ["date"])]
)
@Serializable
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
