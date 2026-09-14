package com.schedule.assistant.data.db

import androidx.room.TypeConverter

/** 类型转换器：当前实体只用到基本类型，这里为后续扩展预留（如 List<Long>、枚举） */
class Converters {

    @TypeConverter
    fun fromList(value: List<Long>?): String = value?.joinToString(",") ?: ""

    @TypeConverter
    fun toList(value: String?): List<Long> =
        value?.takeIf { it.isNotBlank() }?.split(",")?.mapNotNull { it.toLongOrNull() } ?: emptyList()
}
