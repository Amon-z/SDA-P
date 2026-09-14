package com.schedule.assistant.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.schedule.assistant.data.db.entity.ShiftEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftDao {

    @Query("SELECT * FROM shifts WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun observeBetween(startDate: String, endDate: String): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts ORDER BY date DESC")
    fun observeAll(): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts ORDER BY date ASC")
    suspend fun getAllOnce(): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): ShiftEntity?

    /** 同一天重复排班时覆盖（唯一索引保证一天只有一条） */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ShiftEntity)

    @Query("UPDATE shifts SET note = :note, updatedAt = :updatedAt WHERE date = :date")
    suspend fun updateNote(date: String, note: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM shifts WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM shifts WHERE date BETWEEN :startDate AND :endDate")
    suspend fun deleteBetween(startDate: String, endDate: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shifts: List<ShiftEntity>)

    @Query("SELECT date FROM shifts")
    suspend fun getAllDates(): List<String>

    @Query("SELECT COUNT(*) FROM shifts")
    suspend fun count(): Int
}
