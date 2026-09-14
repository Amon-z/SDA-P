package com.schedule.assistant.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RotationPatternDao {

    @Query("SELECT * FROM rotation_patterns ORDER BY isPreset DESC, updatedAt DESC")
    fun observeAll(): Flow<List<RotationPatternEntity>>

    @Query("SELECT * FROM rotation_patterns ORDER BY isPreset DESC, updatedAt DESC")
    suspend fun getAll(): List<RotationPatternEntity>

    @Query("SELECT COUNT(*) FROM rotation_patterns")
    suspend fun count(): Int

    @Insert
    suspend fun insert(entity: RotationPatternEntity): Long

    @Insert
    suspend fun insertAll(entities: List<RotationPatternEntity>)

    @Update
    suspend fun update(entity: RotationPatternEntity)

    @Delete
    suspend fun delete(entity: RotationPatternEntity)

    @Query("DELETE FROM rotation_patterns")
    suspend fun deleteAll()
}
