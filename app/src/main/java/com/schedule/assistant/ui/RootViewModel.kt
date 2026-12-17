package com.schedule.assistant.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.data.prefs.AppSettings
import com.schedule.assistant.data.prefs.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    /** null 表示设置尚未从 DataStore 读取完成，避免启动时先闪到已隐藏的日历页 */
    val settings: StateFlow<AppSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setThemeMode(mode: Int) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }

    fun setDynamicColorEnabled(enabled: Boolean) =
        viewModelScope.launch { settingsRepository.setDynamicColorEnabled(enabled) }

    fun setLanguageMode(mode: Int) = viewModelScope.launch { settingsRepository.setLanguageMode(mode) }

    fun markGuideShown() = viewModelScope.launch { settingsRepository.setGuideShown(true) }

    fun setShowCalendarTab(show: Boolean) =
        viewModelScope.launch { settingsRepository.setShowCalendarTab(show) }

    fun setShowShiftTypesTab(show: Boolean) =
        viewModelScope.launch { settingsRepository.setShowShiftTypesTab(show) }

    fun setShowRemindersTab(show: Boolean) =
        viewModelScope.launch { settingsRepository.setShowRemindersTab(show) }

    fun setShowStatsTab(show: Boolean) =
        viewModelScope.launch { settingsRepository.setShowStatsTab(show) }
}
