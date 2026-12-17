package com.schedule.assistant.data.repository

import com.schedule.assistant.data.db.dao.ReminderRuleDao
import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import com.schedule.assistant.domain.ReminderLeadTime
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderRuleRepository @Inject constructor(
    private val dao: ReminderRuleDao
) {
    fun observeAll(): Flow<List<ReminderRuleEntity>> = dao.observeAll()

    suspend fun getAll(): List<ReminderRuleEntity> = dao.getAll()

    /** 保存规则：开启并设置提前分钟数；关闭时不删除记录，只标记 enabled = false */
    suspend fun save(shiftTypeId: Long, leadMinutes: Int, enabled: Boolean, vibrate: Boolean = true) {
        val existing = dao.getByType(shiftTypeId)
        dao.upsert(
            ReminderRuleEntity(
                id = existing?.id ?: 0,
                shiftTypeId = shiftTypeId,
                leadMinutes = ReminderLeadTime.clamp(leadMinutes),
                enabled = enabled,
                vibrate = vibrate,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteByType(shiftTypeId: Long) = dao.deleteByType(shiftTypeId)
}
