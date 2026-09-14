package com.schedule.assistant.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderRuleDao {

    @Query("SELECT * FROM reminder_rules")
    fun observeAll(): Flow<List<ReminderRuleEntity>>

    @Query("SELECT * FROM reminder_rules")
    suspend fun getAll(): List<ReminderRuleEntity>

    @Query("SELECT * FROM reminder_rules WHERE shiftTypeId = :shiftTypeId LIMIT 1")
    suspend fun getByType(shiftTypeId: Long): ReminderRuleEntity?

    /** 每个班次类型最多一条规则，按类型覆盖写入 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReminderRuleEntity)

    @Query("DELETE FROM reminder_rules WHERE shiftTypeId = :shiftTypeId")
    suspend fun deleteByType(shiftTypeId: Long)

    @Query("DELETE FROM reminder_rules")
    suspend fun deleteAll()
}
