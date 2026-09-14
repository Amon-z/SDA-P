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

    suspend fun getBetween(startDate: String, endDate: String): List<ShiftEntity> =
        dao.getBetween(startDate, endDate)

    fun observeAll(): Flow<List<ShiftEntity>> = dao.observeAll()

    /** 一次性读取全部排班（提醒计算用，不走 Flow） */
    suspend fun getAll(): List<ShiftEntity> = dao.getAllOnce()

    /** 某天的全部排班（可能多条） */
    suspend fun getByDate(date: String): List<ShiftEntity> = dao.getByDate(date)

    suspend fun getById(id: Long): ShiftEntity? = dao.getById(id)

    /** 新增一条排班：同一天可以有多条（P2） */
    suspend fun addShift(date: String, type: ShiftTypeEntity, note: String = ""): Long =
        dao.insert(
            ShiftEntity(
                id = 0,
                date = date,
                shiftTypeId = type.id,
                startTime = type.startTime,
                endTime = type.endTime,
                note = note,
                updatedAt = System.currentTimeMillis()
            )
        )

    /** 更新整条排班（改班次类型或时间） */
    suspend fun updateShift(shift: ShiftEntity) =
        dao.update(shift.copy(updatedAt = System.currentTimeMillis()))

    /** 只改备注 */
    suspend fun updateNote(shiftId: Long, note: String) = dao.updateNote(shiftId, note)

    suspend fun deleteShift(shiftId: Long) = dao.deleteById(shiftId)

    suspend fun deleteByDate(date: String) = dao.deleteByDate(date)

    /** 批量排班：整段覆盖（先清空区间，再写入新排班），与原版本行为一致 */
    suspend fun replaceRange(startDate: String, endDate: String, shifts: List<ShiftEntity>) {
        dao.deleteBetween(startDate, endDate)
        if (shifts.isNotEmpty()) dao.insertAll(shifts)
    }

    suspend fun clearAll() {
        dao.getAllDates().forEach { dao.deleteByDate(it) }
    }

    /** 生成月历需要的班次列表 */
    fun observeMonthMap(month: YearMonth): Flow<List<ShiftEntity>> =
        observeBetween(month.atDay(1).toString(), month.atEndOfMonth().toString())
}
