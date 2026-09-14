package com.schedule.assistant.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftTypeDao {

    @Query("SELECT * FROM shift_types ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ShiftTypeEntity>>

    @Query("SELECT * FROM shift_types ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<ShiftTypeEntity>

    @Query("SELECT * FROM shift_types WHERE id = :id")
    suspend fun getById(id: Long): ShiftTypeEntity?

    @Query("SELECT COUNT(*) FROM shift_types")
    suspend fun count(): Int

    @Insert
    suspend fun insert(entity: ShiftTypeEntity): Long

    @Insert
    suspend fun insertAll(entities: List<ShiftTypeEntity>)

    @Update
    suspend fun update(entity: ShiftTypeEntity)

    @Delete
    suspend fun delete(entity: ShiftTypeEntity)

    @Query("DELETE FROM shift_types")
    suspend fun deleteAll()
}
