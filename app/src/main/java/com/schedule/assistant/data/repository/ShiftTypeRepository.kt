package com.schedule.assistant.data.repository

import com.schedule.assistant.data.db.dao.ShiftTypeDao
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShiftTypeRepository @Inject constructor(
    private val dao: ShiftTypeDao
) {
    fun observeAll(): Flow<List<ShiftTypeEntity>> = dao.observeAll()

    suspend fun getAll(): List<ShiftTypeEntity> = dao.getAll()

    suspend fun getById(id: Long): ShiftTypeEntity? = dao.getById(id)

    suspend fun add(
        name: String,
        startTime: String,
        endTime: String,
        color: Int,
        weight: Int = ShiftTypeEntity.DEFAULT_WEIGHT
    ) {
        val order = (dao.getAll().maxOfOrNull { it.sortOrder } ?: 0) + 1
        dao.insert(
            ShiftTypeEntity(
                name = name.trim(),
                startTime = startTime,
                endTime = endTime,
                color = color,
                weight = ShiftTypeEntity.clampWeight(weight),
                isDefault = false,
                sortOrder = order
            )
        )
    }

    suspend fun update(entity: ShiftTypeEntity) {
        dao.update(entity.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(entity: ShiftTypeEntity) {
        if (entity.isDefault) return // 默认类型不允许删除
        dao.delete(entity)
    }

    /** 首次启动时写入内置班次类型（早班 / 夜班 / 休息） */
    suspend fun ensureDefaults() {
        if (dao.count() > 0) return
        dao.insertAll(
            listOf(
                ShiftTypeEntity(
                    name = "早班", startTime = "08:00", endTime = "18:00",
                    color = 0xFF4CAF50.toInt(), isDefault = true, sortOrder = 1
                ),
                ShiftTypeEntity(
                    name = "夜班", startTime = "20:00", endTime = "08:00",
                    color = 0xFF2196F3.toInt(), isDefault = true, sortOrder = 2
                ),
                ShiftTypeEntity(
                    name = "休息", startTime = "-", endTime = "-",
                    color = 0xFFFF9800.toInt(), isDefault = true, sortOrder = 3
                )
            )
        )
    }
}
