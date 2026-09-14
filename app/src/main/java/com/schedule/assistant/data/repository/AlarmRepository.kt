package com.schedule.assistant.data.repository

import com.schedule.assistant.data.db.dao.AlarmDao
import com.schedule.assistant.data.db.entity.AlarmEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmRepository @Inject constructor(
    private val dao: AlarmDao
) {
    fun observeAll(): Flow<List<AlarmEntity>> = dao.observeAll()

    suspend fun getAll(): List<AlarmEntity> = dao.getAll()

    suspend fun add(alarm: AlarmEntity): Long = dao.insert(alarm)

    suspend fun update(alarm: AlarmEntity) =
        dao.update(alarm.copy(updatedAt = System.currentTimeMillis()))

    suspend fun delete(alarm: AlarmEntity) = dao.delete(alarm)

    suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled)

    suspend fun disableAll() = dao.disableAll()
}
