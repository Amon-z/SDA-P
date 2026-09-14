package com.schedule.assistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BluePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E9FB),
    onPrimaryContainer = Color(0xFF001D33),
    secondary = Color(0xFF03DAC5),
    background = BackgroundLight,
    onBackground = Color(0xFF111827),
    surface = SurfaceLight,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF7F9FC),
    outline = Color(0xFFE8ECF2)
)

private val DarkColors = darkColorScheme(
    primary = BlueLightPrimary,
    onPrimary = Color(0xFF00325A),
    primaryContainer = Color(0xFF00497F),
    onPrimaryContainer = Color(0xFFD3E4FF),
    secondary = Color(0xFF03DAC5),
    background = BackgroundDark,
    onBackground = Color(0xFFECEFF4),
    surface = SurfaceDark,
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF22262E),
    outline = Color(0xFF2B3039)
)

/**
 * 应用主题。
 * @param themeMode 0 = 跟随系统，1 = 浅色，2 = 深色（与原版本设置项语义一致）
 */
@Composable
fun ScheduleTheme(
    themeMode: Int = 0,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content
    )
}
