package com.schedule.assistant.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 应用设置：主题与语言（与原版本的三档语义一致） */
data class AppSettings(
    /** 0 = 跟随系统，1 = 浅色，2 = 深色 */
    val themeMode: Int = 0,
    /** 0 = 跟随系统，1 = 中文，2 = 英文 */
    val languageMode: Int = 0
)

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val themeKey = intPreferencesKey("theme_mode")
    private val languageKey = intPreferencesKey("language_mode")

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[themeKey] ?: 0,
            languageMode = prefs[languageKey] ?: 0
        )
    }

    suspend fun setThemeMode(mode: Int) {
        dataStore.edit { it[themeKey] = mode }
    }

    suspend fun setLanguageMode(mode: Int) {
        dataStore.edit { it[languageKey] = mode }
    }
}
