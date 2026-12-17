package com.schedule.assistant.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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
    /** Android 12+ 是否使用系统壁纸动态取色；默认使用应用主题色 */
    val dynamicColorEnabled: Boolean = false,
    /** 0 = 跟随系统，1 = 中文，2 = 英文 */
    val languageMode: Int = 0,
    /** 是否已经看过首次启动的权限引导 */
    val guideShown: Boolean = false,
    /** 周末与法定节假日是否算休息日（调休上班日始终不算） */
    val restDaysOn: Boolean = true,
    /** 休息日权重：班次权重大于它才会盖过休息日照常上班 */
    val restWeight: Int = 1,
    /** 底部导航栏是否显示日历页 */
    val showCalendarTab: Boolean = true,
    /** 底部导航栏是否显示班次页 */
    val showShiftTypesTab: Boolean = true,
    /** 底部导航栏是否显示提醒页 */
    val showRemindersTab: Boolean = true,
    /** 底部导航栏是否显示统计页 */
    val showStatsTab: Boolean = true
)

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val themeKey = intPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color_enabled")
    private val languageKey = intPreferencesKey("language_mode")
    private val guideKey = booleanPreferencesKey("guide_shown")
    private val restDaysKey = booleanPreferencesKey("rest_days_on")
    private val restWeightKey = intPreferencesKey("rest_weight")
    private val showCalendarTabKey = booleanPreferencesKey("nav_show_calendar")
    private val showShiftTypesTabKey = booleanPreferencesKey("nav_show_shift_types")
    private val showRemindersTabKey = booleanPreferencesKey("nav_show_reminders")
    private val showStatsTabKey = booleanPreferencesKey("nav_show_stats")

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[themeKey] ?: 0,
            dynamicColorEnabled = prefs[dynamicColorKey] ?: false,
            languageMode = prefs[languageKey] ?: 0,
            guideShown = prefs[guideKey] ?: false,
            restDaysOn = prefs[restDaysKey] ?: true,
            restWeight = prefs[restWeightKey] ?: 1,
            showCalendarTab = prefs[showCalendarTabKey] ?: true,
            showShiftTypesTab = prefs[showShiftTypesTabKey] ?: true,
            showRemindersTab = prefs[showRemindersTabKey] ?: true,
            showStatsTab = prefs[showStatsTabKey] ?: true
        )
    }

    suspend fun setThemeMode(mode: Int) {
        dataStore.edit { it[themeKey] = mode }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { it[dynamicColorKey] = enabled }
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

    suspend fun setShowCalendarTab(show: Boolean) {
        dataStore.edit { it[showCalendarTabKey] = show }
    }

    suspend fun setShowShiftTypesTab(show: Boolean) {
        dataStore.edit { it[showShiftTypesTabKey] = show }
    }

    suspend fun setShowRemindersTab(show: Boolean) {
        dataStore.edit { it[showRemindersTabKey] = show }
    }

    suspend fun setShowStatsTab(show: Boolean) {
        dataStore.edit { it[showStatsTabKey] = show }
    }
}
