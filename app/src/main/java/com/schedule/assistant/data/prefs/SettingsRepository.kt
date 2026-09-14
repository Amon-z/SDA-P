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
    val languageMode: Int = 0,
    /** 是否已经看过首次启动的权限引导 */
    val guideShown: Boolean = false,
    /** 周末与法定节假日是否算休息日（调休上班日始终不算） */
    val restDaysOn: Boolean = true,
    /** 休息日权重：班次权重大于它才会盖过休息日照常上班 */
    val restWeight: Int = 1
)

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val themeKey = intPreferencesKey("theme_mode")
    private val languageKey = intPreferencesKey("language_mode")
    private val guideKey = androidx.datastore.preferences.core.booleanPreferencesKey("guide_shown")
    private val restDaysKey = androidx.datastore.preferences.core.booleanPreferencesKey("rest_days_on")
    private val restWeightKey = intPreferencesKey("rest_weight")

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[themeKey] ?: 0,
            languageMode = prefs[languageKey] ?: 0,
            guideShown = prefs[guideKey] ?: false,
            restDaysOn = prefs[restDaysKey] ?: true,
            restWeight = prefs[restWeightKey] ?: 1
        )
    }

    suspend fun setThemeMode(mode: Int) {
        dataStore.edit { it[themeKey] = mode }
    }

    suspend fun setLanguageMode(mode: Int) {
        dataStore.edit { it[languageKey] = mode }
    }

    suspend fun setGuideShown(shown: Boolean) {
        dataStore.edit { it[guideKey] = shown }
    }

    suspend fun setRestDaysOn(on: Boolean) {
        dataStore.edit { it[restDaysKey] = on }
    }

    suspend fun setRestWeight(weight: Int) {
        dataStore.edit { it[restWeightKey] = weight.coerceIn(0, 9) }
    }
}
