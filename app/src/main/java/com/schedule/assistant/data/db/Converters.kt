package com.schedule.assistant.data.db

import androidx.room.TypeConverter

/** 类型转换器：当前实体只用到基本类型，这里为后续扩展预留（如 List<Long>、枚举） */
class Converters {

    /**
     * 周期序列的存储格式：用逗号分隔的类型 id，`-` 表示该天不排班。
     * 例："1,1,2,2,3,3"（白白夜夜休休）
     */
    @TypeConverter
    fun fromNullableList(value: List<Long?>?): String =
        value?.joinToString(",") { it?.toString() ?: "-" } ?: ""

    @TypeConverter
    fun toNullableList(value: String?): List<Long?> =
        value?.takeIf { it.isNotBlank() }?.split(",")?.map {
            if (it == "-" || it.isBlank()) null else it.toLongOrNull()
        } ?: emptyList()
}
