package com.schedule.assistant.ui.theme

import android.os.Build
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {

    @Test
    fun `动态取色仅在 Android 12 及以上且开关开启时生效`() {
        assertFalse(shouldUseDynamicColor(enabled = false, sdkInt = Build.VERSION_CODES.S))
        assertFalse(shouldUseDynamicColor(enabled = true, sdkInt = Build.VERSION_CODES.R))
        assertTrue(shouldUseDynamicColor(enabled = true, sdkInt = Build.VERSION_CODES.S))
        assertTrue(shouldUseDynamicColor(enabled = true, sdkInt = Build.VERSION_CODES.TIRAMISU))
    }
}
