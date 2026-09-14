package com.schedule.assistant.data.repository

import com.schedule.assistant.data.db.dao.RotationPatternDao
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.domain.RotationScheduler
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RotationPatternRepository @Inject constructor(
    private val dao: RotationPatternDao,
    private val shiftTypeRepository: ShiftTypeRepository
) {
    fun observeAll(): Flow<List<RotationPatternEntity>> = dao.observeAll()

    suspend fun getAll(): List<RotationPatternEntity> = dao.getAll()

    suspend fun save(pattern: RotationPatternEntity) {
        if (pattern.id == 0L) {
            dao.insert(pattern.copy(updatedAt = System.currentTimeMillis()))
        } else {
            dao.update(pattern.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun delete(pattern: RotationPatternEntity) {
        if (pattern.isPreset) return // 内置预设不允许删除
        dao.delete(pattern)
    }

    /** 首次启动写入内置班制预设（白白夜夜休休 / 做二休二 / …） */
    suspend fun ensurePresets() {
        val types = shiftTypeRepository.getAll()
        if (types.isEmpty()) return
        val existing = dao.getAll().filter { it.isPreset }.map { it.name }.toSet()
        val today = LocalDate.now().toString()
        val toInsert = RotationScheduler.PRESETS
            .filter { it.name !in existing }
            .mapNotNull { preset ->
                val ids = preset.cycle.map { name ->
                    name?.let { n -> types.firstOrNull { it.name == n }?.id }
                }
                val wanted = preset.cycle.count { it != null }
                val resolved = ids.count { it != null }
                // 有需要排班的天却找不到对应类型（例如用户删过该类型）→ 跳过这个预设
                if (wanted != resolved) return@mapNotNull null
                RotationPatternEntity(
                    name = preset.name,
                    sequence = ids,
                    anchorDate = today,
                    skipHolidays = false,
                    isPreset = true
                )
            }
        if (toInsert.isNotEmpty()) dao.insertAll(toInsert)
    }
}
