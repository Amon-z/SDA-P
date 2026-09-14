package com.schedule.assistant.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 记录当前已经写进系统闹钟的提醒。
 *
 * 为什么需要它：班次被删除或修改后，必须把旧的那批系统闹钟取消掉，否则会出现幽灵提醒。
 * 原版本正是因为没有这套记录、而且取消时构造的 PendingIntent 与注册时不一致，
 * 导致删除闹钟后仍然会响。
 */
@Singleton
class ScheduledReminderStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val codesKey = stringSetPreferencesKey("scheduled_reminder_codes")
    private val timeKey = longPreferencesKey("scheduled_reminder_at")

    suspend fun currentCodes(): Set<String> = dataStore.data.first()[codesKey] ?: emptySet()

    suspend fun save(codes: Set<String>) {
        dataStore.edit {
            it[codesKey] = codes
            it[timeKey] = System.currentTimeMillis()
        }
    }

    suspend fun lastScheduledAt(): Long = dataStore.data.first()[timeKey] ?: 0L
}
