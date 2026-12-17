package com.schedule.assistant.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.schedule.assistant.data.db.entity.ShiftEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftDao {

    @Query("SELECT * FROM shifts WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun observeBetween(startDate: String, endDate: String): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    suspend fun getBetween(startDate: String, endDate: String): List<ShiftEntity>

    @Query("SELECT * FROM shifts ORDER BY date DESC")
    fun observeAll(): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts ORDER BY date ASC")
    suspend fun getAllOnce(): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE date = :date LIMIT 1")
    suspend fun getFirstByDate(date: String): ShiftEntity?

    /** 某一天的全部排班（P2 起支持一天多条） */
    @Query("SELECT * FROM shifts WHERE date = :date ORDER BY startTime ASC, id ASC")
    suspend fun getByDate(date: String): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE date IN (:dates) ORDER BY date ASC, startTime ASC, id ASC")
    suspend fun getByDates(dates: List<String>): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ShiftEntity?

    /** 新增一条排班（同一天可以有多条） */
    @Insert
    suspend fun insert(entity: ShiftEntity): Long

    @Update
    suspend fun update(entity: ShiftEntity)

    @Query("UPDATE shifts SET note = :note, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateNote(id: Long, note: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM shifts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM shifts WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM shifts WHERE date IN (:dates)")
    suspend fun deleteByDates(dates: List<String>)

    @Query("DELETE FROM shifts WHERE date BETWEEN :startDate AND :endDate")
    suspend fun deleteBetween(startDate: String, endDate: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shifts: List<ShiftEntity>)

    @Query("SELECT date FROM shifts")
    suspend fun getAllDates(): List<String>

    @Query("SELECT COUNT(*) FROM shifts")
    suspend fun count(): Int

    @Query("DELETE FROM shifts")
    suspend fun deleteAll()

    /**
     * 原子替换若干离散日期的排班：先删除这些日期的旧记录，再写入新记录。
     * 未被选中的日期不受影响。分批写入避免 SQLite 的绑定参数数量上限。
     */
    @Transaction
    suspend fun replaceDates(dates: List<String>, shifts: List<ShiftEntity>) {
        if (dates.isEmpty()) return
        dates.chunked(MAX_IN_BATCH).forEach { chunk -> deleteByDates(chunk) }
        shifts.chunked(MAX_IN_BATCH).forEach { chunk -> insertAll(chunk) }
    }

    private companion object {
        const val MAX_IN_BATCH = 500
    }
}
