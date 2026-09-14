package com.schedule.assistant.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 同步配置 */
data class SyncSettings(
    val enabled: Boolean = false,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val remotePath: String = "schedule-assistant/sync.json",
    val autoSyncEnabled: Boolean = false,
    val lastSyncAt: Long = 0L,
    val lastSyncMessage: String = ""
)

@Singleton
class SyncSettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val enabledKey = booleanPreferencesKey("sync_enabled")
    private val urlKey = stringPreferencesKey("sync_url")
    private val userKey = stringPreferencesKey("sync_user")
    private val passwordKey = stringPreferencesKey("sync_password")
    private val pathKey = stringPreferencesKey("sync_path")
    private val autoKey = booleanPreferencesKey("sync_auto")
    private val lastAtKey = longPreferencesKey("sync_last_at")
    private val lastMsgKey = stringPreferencesKey("sync_last_message")

    val settings: Flow<SyncSettings> = dataStore.data.map { p ->
        SyncSettings(
            enabled = p[enabledKey] ?: false,
            serverUrl = p[urlKey] ?: "",
            username = p[userKey] ?: "",
            password = p[passwordKey] ?: "",
            remotePath = p[pathKey] ?: "schedule-assistant/sync.json",
            autoSyncEnabled = p[autoKey] ?: false,
            lastSyncAt = p[lastAtKey] ?: 0L,
            lastSyncMessage = p[lastMsgKey] ?: ""
        )
    }

    suspend fun current(): SyncSettings = settings.first()

    suspend fun save(
        enabled: Boolean,
        serverUrl: String,
        username: String,
        password: String,
        remotePath: String,
        autoSyncEnabled: Boolean
    ) {
        dataStore.edit {
            it[enabledKey] = enabled
            it[urlKey] = serverUrl.trim()
            it[userKey] = username.trim()
            it[passwordKey] = password
            it[pathKey] = remotePath.trim().ifBlank { "schedule-assistant/sync.json" }
            it[autoKey] = autoSyncEnabled
        }
    }

    suspend fun recordResult(message: String) {
        dataStore.edit {
            it[lastMsgKey] = message
            it[lastAtKey] = System.currentTimeMillis()
        }
    }
}
