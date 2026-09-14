package com.schedule.assistant.data.repository

import com.schedule.assistant.data.db.dao.ShiftDao
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShiftRepository @Inject constructor(
    private val dao: ShiftDao
) {
    fun observeBetween(startDate: String, endDate: String): Flow<List<ShiftEntity>> =
        dao.observeBetween(startDate, endDate)

    fun observeAll(): Flow<List<ShiftEntity>> = dao.observeAll()

    /** 一次性读取全部排班（提醒计算用，不走 Flow） */
    suspend fun getAll(): List<ShiftEntity> = dao.getAllOnce()

    suspend fun getByDate(date: String): ShiftEntity? = dao.getByDate(date)

    /** 排班：同一天已有记录时覆盖 */
    suspend fun setShift(date: String, type: ShiftTypeEntity, note: String? = null) {
        val existing = dao.getByDate(date)
        dao.upsert(
            ShiftEntity(
                id = existing?.id ?: 0,
                date = date,
                shiftTypeId = type.id,
                startTime = type.startTime,
                endTime = type.endTime,
                note = note ?: existing?.note ?: "",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateNote(date: String, note: String) {
        if (dao.getByDate(date) == null) return
        dao.updateNote(date, note)
    }

    suspend fun deleteByDate(date: String) = dao.deleteByDate(date)

    /** 批量排班：整段覆盖（先清空区间，再写入新排班），与原版本行为一致 */
    suspend fun replaceRange(startDate: String, endDate: String, shifts: List<ShiftEntity>) {
        dao.deleteBetween(startDate, endDate)
        if (shifts.isNotEmpty()) dao.insertAll(shifts)
    }

    suspend fun clearAll() {
        dao.getAllDates().forEach { dao.deleteByDate(it) }
    }

    /** 生成月历需要的班次映射（date → shift） */
    fun observeMonthMap(month: YearMonth): Flow<List<ShiftEntity>> =
        observeBetween(month.atDay(1).toString(), month.atEndOfMonth().toString())
}
