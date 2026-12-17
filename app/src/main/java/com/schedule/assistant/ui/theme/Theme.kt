package com.schedule.assistant.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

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
 * @param dynamicColor 是否在 Android 12+ 使用系统壁纸动态取色；关闭时使用应用默认主题色
 */
@Composable
fun ScheduleTheme(
    themeMode: Int = 0,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val colorScheme = when {
        shouldUseDynamicColor(dynamicColor, Build.VERSION.SDK_INT) ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

/** Android 12（API 31）起才提供系统动态取色。 */
internal fun isDynamicColorSupported(sdkInt: Int): Boolean =
    sdkInt >= Build.VERSION_CODES.S

internal fun shouldUseDynamicColor(enabled: Boolean, sdkInt: Int): Boolean =
    enabled && isDynamicColorSupported(sdkInt)

/** 当前实际生效的主题是否为深色，兼容应用内手动选择与跟随系统。 */
@Composable
internal fun isAppInDarkTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f
