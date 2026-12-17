package com.schedule.assistant.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `底栏开关缺省全部显示，并可分别关闭和重新开启`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(tempFolder.newFolder(), "settings.preferences_pb") }
            )
            val repository = SettingsRepository(store)

            val defaults = repository.settings.first()
            assertTrue(defaults.showCalendarTab)
            assertTrue(defaults.showShiftTypesTab)
            assertTrue(defaults.showRemindersTab)
            assertTrue(defaults.showStatsTab)

            repository.setShowCalendarTab(false)
            repository.setShowShiftTypesTab(false)
            repository.setShowRemindersTab(false)
            repository.setShowStatsTab(false)

            val hidden = repository.settings.first()
            assertFalse(hidden.showCalendarTab)
            assertFalse(hidden.showShiftTypesTab)
            assertFalse(hidden.showRemindersTab)
            assertFalse(hidden.showStatsTab)

            repository.setShowRemindersTab(true)
            assertTrue(repository.settings.first().showRemindersTab)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `动态取色缺省关闭并可开启和关闭`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(tempFolder.newFolder(), "dynamic_color.preferences_pb") }
            )
            val repository = SettingsRepository(store)

            assertFalse(repository.settings.first().dynamicColorEnabled)

            repository.setDynamicColorEnabled(true)
            assertTrue(repository.settings.first().dynamicColorEnabled)

            repository.setDynamicColorEnabled(false)
            assertFalse(repository.settings.first().dynamicColorEnabled)
        } finally {
            scope.cancel()
        }
    }
}
