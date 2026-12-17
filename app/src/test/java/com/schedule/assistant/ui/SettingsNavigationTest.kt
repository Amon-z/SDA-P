package com.schedule.assistant.ui

import com.schedule.assistant.data.prefs.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsNavigationTest {

    @Test
    fun `默认设置显示全部五个底栏页面`() {
        val settings = AppSettings()

        assertTrue(settings.showCalendarTab)
        assertTrue(settings.showShiftTypesTab)
        assertTrue(settings.showRemindersTab)
        assertTrue(settings.showStatsTab)
        assertEquals(
            listOf(Tab.Home, Tab.ShiftTypes, Tab.Reminders, Tab.Stats, Tab.Profile),
            visibleTabs(settings)
        )
    }

    @Test
    fun `隐藏所有可隐藏项后仍保留我的`() {
        val settings = AppSettings(
            showCalendarTab = false,
            showShiftTypesTab = false,
            showRemindersTab = false,
            showStatsTab = false
        )

        assertEquals(listOf(Tab.Profile), visibleTabs(settings))
    }

    @Test
    fun `选择隐藏部分页面时保留原有顺序`() {
        val settings = AppSettings(
            showCalendarTab = false,
            showRemindersTab = false
        )

        assertEquals(
            listOf(Tab.ShiftTypes, Tab.Stats, Tab.Profile),
            visibleTabs(settings)
        )
    }
}
