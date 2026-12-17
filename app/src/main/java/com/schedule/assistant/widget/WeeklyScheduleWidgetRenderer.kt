package com.schedule.assistant.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.schedule.assistant.MainActivity
import com.schedule.assistant.R

/** 小组件布局：4×4 使用标准七行，4×2 仍保持七行并缩小字号和间距。 */
internal enum class WeeklyWidgetLayout(val layoutRes: Int) {
    FULL(R.layout.widget_weekly_schedule_v2),
    SMALL(R.layout.widget_weekly_schedule_4x2)
}

private const val SMALL_LAYOUT_MAX_HEIGHT_DP = 180

private const val THEME_MODE_LIGHT = 1
private const val THEME_MODE_DARK = 2

/** 小组件显式配色，避免桌面宿主缓存布局后无法随系统或应用内主题切换。 */
internal enum class WeeklyWidgetTheme(
    val rootBackgroundRes: Int,
    val todayBackgroundRes: Int,
    val emptySlotBackgroundRes: Int,
    val primaryTextColorRes: Int,
    val secondaryTextColorRes: Int
) {
    LIGHT(
        rootBackgroundRes = R.drawable.widget_background_light,
        todayBackgroundRes = R.drawable.widget_today_background_light,
        emptySlotBackgroundRes = R.drawable.widget_slot_empty_light,
        primaryTextColorRes = R.color.widget_text_primary_light,
        secondaryTextColorRes = R.color.widget_text_secondary_light
    ),
    DARK(
        rootBackgroundRes = R.drawable.widget_background_dark,
        todayBackgroundRes = R.drawable.widget_today_background_dark,
        emptySlotBackgroundRes = R.drawable.widget_slot_empty_dark,
        primaryTextColorRes = R.color.widget_text_primary_dark,
        secondaryTextColorRes = R.color.widget_text_secondary_dark
    )
}

/** 与“我的 -> 主题”设置一致：0 跟随系统，1 浅色，2 深色。 */
internal fun resolveWeeklyWidgetTheme(context: Context, themeMode: Int): WeeklyWidgetTheme {
    val useDark = when (themeMode) {
        THEME_MODE_LIGHT -> false
        THEME_MODE_DARK -> true
        else -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
    }
    return if (useDark) WeeklyWidgetTheme.DARK else WeeklyWidgetTheme.LIGHT
}

/**
 * 按小组件可用高度选择布局。
 *
 * 桌面通常以 4×4≈250dp、4×3≈180dp、4×2≈110dp 上报尺寸；尺寸缺失时保留标准布局，
 * 4×2 使用同样的周一到周日七行排列，仅缩小行高、间距和字号。
 */
internal fun selectWeeklyWidgetLayout(minHeightDp: Int): WeeklyWidgetLayout =
    if (minHeightDp in 1 until SMALL_LAYOUT_MAX_HEIGHT_DP) {
        WeeklyWidgetLayout.SMALL
    } else {
        WeeklyWidgetLayout.FULL
    }

/** 将本周排班模型绑定到 RemoteViews。独立出来便于用 Robolectric 验证布局绑定。 */
internal object WeeklyScheduleWidgetRenderer {

    private data class SlotStyle(
        val color: Int,
        val drawableRes: Int
    )

    /** 与班次类型调色板保持一致；使用独立背景资源，避免 RemoteViews 远程着色串色。 */
    private val slotStyles = listOf(
        SlotStyle(0xFF4CAF50.toInt(), R.drawable.widget_slot_green),
        SlotStyle(0xFF2196F3.toInt(), R.drawable.widget_slot_blue),
        SlotStyle(0xFFFF9800.toInt(), R.drawable.widget_slot_orange),
        SlotStyle(0xFF9C27B0.toInt(), R.drawable.widget_slot_purple),
        SlotStyle(0xFFF44336.toInt(), R.drawable.widget_slot_red),
        SlotStyle(0xFF00BCD4.toInt(), R.drawable.widget_slot_cyan),
        SlotStyle(0xFF795548.toInt(), R.drawable.widget_slot_brown),
        SlotStyle(0xFF607D8B.toInt(), R.drawable.widget_slot_blue_gray)
    )

    private data class DayViewIds(
        val container: Int,
        val label: Int,
        val slot1Frame: Int,
        val slot1Background: Int,
        val slot1Text: Int,
        val slot2Frame: Int,
        val slot2Background: Int,
        val slot2Text: Int,
        val empty: Int,
        val overflow: Int
    )

    private val dayIds = listOf(
        DayViewIds(
            R.id.widget_day_row_0, R.id.widget_day_label_0,
            R.id.widget_slot_1_frame_0, R.id.widget_slot_1_bg_0, R.id.widget_slot_1_text_0,
            R.id.widget_slot_2_frame_0, R.id.widget_slot_2_bg_0, R.id.widget_slot_2_text_0,
            R.id.widget_empty_0, R.id.widget_overflow_0
        ),
        DayViewIds(
            R.id.widget_day_row_1, R.id.widget_day_label_1,
            R.id.widget_slot_1_frame_1, R.id.widget_slot_1_bg_1, R.id.widget_slot_1_text_1,
            R.id.widget_slot_2_frame_1, R.id.widget_slot_2_bg_1, R.id.widget_slot_2_text_1,
            R.id.widget_empty_1, R.id.widget_overflow_1
        ),
        DayViewIds(
            R.id.widget_day_row_2, R.id.widget_day_label_2,
            R.id.widget_slot_1_frame_2, R.id.widget_slot_1_bg_2, R.id.widget_slot_1_text_2,
            R.id.widget_slot_2_frame_2, R.id.widget_slot_2_bg_2, R.id.widget_slot_2_text_2,
            R.id.widget_empty_2, R.id.widget_overflow_2
        ),
        DayViewIds(
            R.id.widget_day_row_3, R.id.widget_day_label_3,
            R.id.widget_slot_1_frame_3, R.id.widget_slot_1_bg_3, R.id.widget_slot_1_text_3,
            R.id.widget_slot_2_frame_3, R.id.widget_slot_2_bg_3, R.id.widget_slot_2_text_3,
            R.id.widget_empty_3, R.id.widget_overflow_3
        ),
        DayViewIds(
            R.id.widget_day_row_4, R.id.widget_day_label_4,
            R.id.widget_slot_1_frame_4, R.id.widget_slot_1_bg_4, R.id.widget_slot_1_text_4,
            R.id.widget_slot_2_frame_4, R.id.widget_slot_2_bg_4, R.id.widget_slot_2_text_4,
            R.id.widget_empty_4, R.id.widget_overflow_4
        ),
        DayViewIds(
            R.id.widget_day_row_5, R.id.widget_day_label_5,
            R.id.widget_slot_1_frame_5, R.id.widget_slot_1_bg_5, R.id.widget_slot_1_text_5,
            R.id.widget_slot_2_frame_5, R.id.widget_slot_2_bg_5, R.id.widget_slot_2_text_5,
            R.id.widget_empty_5, R.id.widget_overflow_5
        ),
        DayViewIds(
            R.id.widget_day_row_6, R.id.widget_day_label_6,
            R.id.widget_slot_1_frame_6, R.id.widget_slot_1_bg_6, R.id.widget_slot_1_text_6,
            R.id.widget_slot_2_frame_6, R.id.widget_slot_2_bg_6, R.id.widget_slot_2_text_6,
            R.id.widget_empty_6, R.id.widget_overflow_6
        )
    )

    fun build(
        context: Context,
        model: WeeklyScheduleModel,
        layout: WeeklyWidgetLayout = WeeklyWidgetLayout.FULL,
        theme: WeeklyWidgetTheme = resolveWeeklyWidgetTheme(context, themeMode = 0)
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layout.layoutRes)
        val primaryTextColor = context.getColor(theme.primaryTextColorRes)
        val secondaryTextColor = context.getColor(theme.secondaryTextColorRes)

        // XML 静态背景/文字颜色只用于首次预览；桌面复用 View 时只有显式 action 会重新应用。
        views.setInt(R.id.widget_root, "setBackgroundResource", theme.rootBackgroundRes)
        views.setTextViewText(R.id.widget_title, context.getString(R.string.weekly_widget_title))
        views.setTextColor(R.id.widget_title, primaryTextColor)
        views.setTextViewText(R.id.widget_date_range, model.rangeLabel)
        views.setTextColor(R.id.widget_date_range, secondaryTextColor)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        model.days.forEachIndexed { index, day ->
            val ids = dayIds[index]
            views.setTextViewText(ids.label, "周${day.weekdayLabel} ${day.dayOfMonth}")
            views.setTextColor(ids.label, primaryTextColor)
            views.setInt(
                ids.container,
                "setBackgroundResource",
                if (day.isToday) theme.todayBackgroundRes
                else R.drawable.widget_day_background
            )
            views.setImageViewResource(ids.slot1Background, theme.emptySlotBackgroundRes)
            views.setImageViewResource(ids.slot2Background, theme.emptySlotBackgroundRes)
            views.setTextColor(ids.empty, secondaryTextColor)
            views.setTextColor(ids.overflow, secondaryTextColor)

            val first = day.shifts.getOrNull(0)
            val second = day.shifts.getOrNull(1)
            if (first == null) {
                views.setViewVisibility(ids.slot1Frame, View.GONE)
                views.setViewVisibility(ids.slot2Frame, View.GONE)
                views.setViewVisibility(ids.empty, View.VISIBLE)
                views.setViewVisibility(ids.overflow, View.GONE)
            } else {
                views.setViewVisibility(ids.empty, View.GONE)
                bindSlot(views, ids.slot1Frame, ids.slot1Background, ids.slot1Text, first)

                if (second == null) {
                    views.setViewVisibility(ids.slot2Frame, View.GONE)
                } else {
                    bindSlot(views, ids.slot2Frame, ids.slot2Background, ids.slot2Text, second)
                }

                if (day.extraCount > 0) {
                    views.setTextViewText(ids.overflow, "+${day.extraCount}")
                    views.setViewVisibility(ids.overflow, View.VISIBLE)
                } else {
                    views.setViewVisibility(ids.overflow, View.GONE)
                }
            }
        }
        return views
    }

    private fun bindSlot(
        views: RemoteViews,
        frameId: Int,
        backgroundId: Int,
        textId: Int,
        shift: WidgetShift
    ) {
        val style = slotStyleFor(shift.color)
        views.setViewVisibility(frameId, View.VISIBLE)
        // 直接切换固定圆角的色块资源：不依赖远程 ColorFilter，圆角也不会随宽高被拉伸。
        views.setImageViewResource(backgroundId, style.drawableRes)
        views.setTextViewText(textId, shift.label)
        views.setTextColor(textId, contrastTextColor(style.color))
    }

    private fun slotStyleFor(color: Int): SlotStyle =
        slotStyles.firstOrNull { it.color == color }
            ?: slotStyles.minBy { colorDistance(color, it.color) }

    private fun colorDistance(first: Int, second: Int): Long {
        val red = (Color.red(first) - Color.red(second)).toLong()
        val green = (Color.green(first) - Color.green(second)).toLong()
        val blue = (Color.blue(first) - Color.blue(second)).toLong()
        return red * red + green * green + blue * blue
    }

    private fun contrastTextColor(background: Int): Int {
        val luminance = (0.299 * Color.red(background) +
            0.587 * Color.green(background) +
            0.114 * Color.blue(background)) / 255.0
        // 预设色中的橙色已接近阈值，提高阈值可避免其文字被误判成黑色。
        return if (luminance > 0.8) Color.BLACK else Color.WHITE
    }
}
