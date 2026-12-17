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

    /** 若干离散日期的全部排班，供批量操作保存撤销快照。 */
    suspend fun getByDates(dates: Collection<String>): List<ShiftEntity> =
        dates.distinct().sorted().chunked(500).flatMap { chunk -> dao.getByDates(chunk) }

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

    /** 原子替换若干离散日期：每个日期写入指定的新排班列表，传空列表即清除。 */
    suspend fun replaceDates(dates: Collection<String>, shifts: List<ShiftEntity>) {
        val dateKeys = dates.distinct().sorted()
        if (dateKeys.isEmpty()) return
        val selected = dateKeys.toSet()
        val safeShifts = shifts.filter { it.date in selected }
        dao.replaceDates(dateKeys, safeShifts)
    }

    /** 批量把若干日期设置成同一种班次（每天一条，清空旧备注）。 */
    suspend fun setShiftOnDates(
        dates: Collection<String>,
        type: ShiftTypeEntity
    ): List<ShiftEntity> {
        val now = System.currentTimeMillis()
        val newShifts = dates.distinct().sorted().map { date ->
            ShiftEntity(
                id = 0,
                date = date,
                shiftTypeId = type.id,
                startTime = type.startTime,
                endTime = type.endTime,
                note = "",
                updatedAt = now
            )
        }
        replaceDates(newShifts.map { it.date }, newShifts)
        return newShifts
    }

    /** 批量清除若干日期的全部排班。 */
    suspend fun clearDates(dates: Collection<String>) = replaceDates(dates, emptyList())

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
