package com.schedule.assistant.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExactAlarmPermissionTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `精确闹钟授权页携带当前应用包名`() {
        val intent = ExactAlarmPermission.requestIntent(context)

        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, intent.action)
        assertEquals("package", intent.data?.scheme)
        assertEquals(context.packageName, intent.data?.schemeSpecificPart)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun `精确闹钟授权页无法打开时回退到应用详情页`() {
        val launched = mutableListOf<Intent>()

        val opened = ExactAlarmPermission.openSettings(context) { intent ->
            if (intent.action == Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) {
                throw ActivityNotFoundException("OEM 不支持直达授权页")
            }
            launched += intent
        }

        assertTrue(opened)
        val fallback = launched.single()
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, fallback.action)
        assertEquals("package", fallback.data?.scheme)
        assertEquals(context.packageName, fallback.data?.schemeSpecificPart)
        assertNotNull(fallback.data)
    }

    @Test
    fun `精确闹钟授权页可直接打开时不额外跳转`() {
        val launched = mutableListOf<Intent>()

        val opened = ExactAlarmPermission.openSettings(context) { launched += it }

        assertTrue(opened)
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, launched.single().action)
    }
}
