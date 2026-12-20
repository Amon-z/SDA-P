package com.schedule.assistant.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.schedule.assistant.R
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeeklyScheduleWidgetRendererTest {

    @Test
    fun `RemoteViews 按前两天、今天和后四天绑定班次、空状态和溢出数量`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val today = LocalDate.of(2026, 12, 17)
        val greenType = ShiftTypeEntity(
            id = 1L,
            name = "门诊早班",
            startTime = "08:00",
            endTime = "18:00",
            color = 0xFF4CAF50.toInt()
        )
        val orangeType = ShiftTypeEntity(
            id = 2L,
            name = "午间班",
            startTime = "12:00",
            endTime = "14:00",
            color = 0xFFFF9800.toInt()
        )
        val shifts = listOf(
            shift(today, greenType, "08:00", 1L),
            shift(today, orangeType, "12:00", 2L),
            shift(today, greenType, "18:00", 3L)
        )
        val model = WeeklyScheduleBuilder.build(today, shifts, listOf(greenType, orangeType))
        val remoteViews = WeeklyScheduleWidgetRenderer.build(context, model)

        val rendered = remoteViews.apply(context, FrameLayout(context))

        assertEquals(
            listOf("周二 15", "周三 16", "周四 17", "周五 18", "周六 19", "周日 20", "周一 21"),
            DAY_LABEL_IDS.map { rendered.findViewById<TextView>(it).text.toString() }
        )
        assertEquals(
            "12月15日 - 12月21日",
            rendered.findViewById<TextView>(R.id.widget_date_range).text.toString()
        )
        assertEquals(
            View.VISIBLE,
            rendered.findViewById<View>(R.id.widget_empty_0).visibility
        )
        assertEquals(
            View.GONE,
            rendered.findViewById<View>(R.id.widget_slot_1_frame_0).visibility
        )
        assertEquals(
            View.VISIBLE,
            rendered.findViewById<View>(R.id.widget_slot_1_frame_2).visibility
        )
        assertEquals(
            View.VISIBLE,
            rendered.findViewById<View>(R.id.widget_slot_2_frame_2).visibility
        )
        assertEquals(
            "门诊早班",
            rendered.findViewById<TextView>(R.id.widget_slot_1_text_2).text.toString()
        )
        assertEquals(
            "午间班",
            rendered.findViewById<TextView>(R.id.widget_slot_2_text_2).text.toString()
        )
        assertSlotColor(
            rendered.findViewById(R.id.widget_slot_1_bg_2),
            0xFF4CAF50.toInt()
        )
        assertSlotColor(
            rendered.findViewById(R.id.widget_slot_2_bg_2),
            0xFFFF9800.toInt()
        )
        assertEquals(
            context.getColor(R.color.widget_text_primary_light),
            rendered.findViewById<TextView>(R.id.widget_slot_2_text_2).currentTextColor
        )
        assertEquals(
            0.16f,
            rendered.findViewById<ImageView>(R.id.widget_slot_1_bg_2).alpha,
            0.0001f
        )
        assertEquals(
            1f,
            rendered.findViewById<ImageView>(R.id.widget_slot_1_bg_0).alpha,
            0.0001f
        )
        assertEquals(
            "+1",
            rendered.findViewById<TextView>(R.id.widget_overflow_2).text.toString()
        )
        assertEquals(
            View.VISIBLE,
            rendered.findViewById<View>(R.id.widget_overflow_2).visibility
        )
    }

    @Test
    fun `按可用高度在 4x2 七行缩小布局与标准布局之间切换`() {
        assertEquals(WeeklyWidgetLayout.SMALL, selectWeeklyWidgetLayout(110))
        assertEquals(WeeklyWidgetLayout.SMALL, selectWeeklyWidgetLayout(179))
        assertEquals(WeeklyWidgetLayout.FULL, selectWeeklyWidgetLayout(180))
        assertEquals(WeeklyWidgetLayout.FULL, selectWeeklyWidgetLayout(250))
        assertEquals(WeeklyWidgetLayout.FULL, selectWeeklyWidgetLayout(0))
    }

    @Test
    fun `4x2 仍按前两天、今天和后四天七行横向排列并缩小行高与字号`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val today = LocalDate.of(2026, 12, 17)
        val greenType = ShiftTypeEntity(
            id = 1L,
            name = "门诊早班",
            startTime = "08:00",
            endTime = "18:00",
            color = 0xFF4CAF50.toInt()
        )
        val orangeType = ShiftTypeEntity(
            id = 2L,
            name = "午间班",
            startTime = "12:00",
            endTime = "14:00",
            color = 0xFFFF9800.toInt()
        )
        val lastDay = LocalDate.of(2026, 12, 21)
        val shifts = listOf(
            shift(today, greenType, "08:00", 1L),
            shift(today, orangeType, "12:00", 2L),
            shift(today, greenType, "18:00", 3L),
            shift(lastDay, orangeType, "12:00", 4L)
        )
        val model = WeeklyScheduleBuilder.build(today, shifts, listOf(greenType, orangeType))
        val rendered = WeeklyScheduleWidgetRenderer.build(
            context,
            model,
            WeeklyWidgetLayout.SMALL
        ).apply(context, FrameLayout(context))
        val standard = WeeklyScheduleWidgetRenderer.build(context, model)
            .apply(context, FrameLayout(context))

        val weekRow = requireNotNull(rendered.findViewById<LinearLayout>(R.id.widget_week_row))
        assertEquals(LinearLayout.VERTICAL, weekRow.orientation)
        assertEquals(7, weekRow.childCount)
        assertEquals(
            DAY_ROW_IDS,
            (0 until weekRow.childCount).map { weekRow.getChildAt(it).id }
        )
        assertTrue(
            rendered.findViewById<TextView>(R.id.widget_day_label_2).textSize <
                standard.findViewById<TextView>(R.id.widget_day_label_2).textSize
        )
        assertEquals(
            listOf("周二 15", "周三 16", "周四 17", "周五 18", "周六 19", "周日 20", "周一 21"),
            DAY_LABEL_IDS.map { rendered.findViewById<TextView>(it).text.toString() }
        )
        assertEquals(
            View.VISIBLE,
            rendered.findViewById<View>(R.id.widget_empty_0).visibility
        )
        assertEquals(
            View.GONE,
            rendered.findViewById<View>(R.id.widget_slot_1_frame_0).visibility
        )
        assertEquals(
            View.GONE,
            rendered.findViewById<View>(R.id.widget_slot_2_frame_0).visibility
        )
        assertEquals(
            "门诊早班",
            rendered.findViewById<TextView>(R.id.widget_slot_1_text_2).text.toString()
        )
        assertEquals(
            "午间班",
            rendered.findViewById<TextView>(R.id.widget_slot_2_text_2).text.toString()
        )
        assertSlotColor(
            rendered.findViewById(R.id.widget_slot_1_bg_2),
            0xFF4CAF50.toInt()
        )
        assertSlotColor(
            rendered.findViewById(R.id.widget_slot_2_bg_2),
            0xFFFF9800.toInt()
        )
        assertEquals(
            "+1",
            rendered.findViewById<TextView>(R.id.widget_overflow_2).text.toString()
        )
        assertEquals(
            View.VISIBLE,
            rendered.findViewById<View>(R.id.widget_overflow_2).visibility
        )
        assertEquals(
            View.VISIBLE,
            rendered.findViewById<View>(R.id.widget_slot_1_frame_6).visibility
        )
        assertEquals(
            View.GONE,
            rendered.findViewById<View>(R.id.widget_slot_2_frame_6).visibility
        )
        assertEquals(
            View.GONE,
            rendered.findViewById<View>(R.id.widget_overflow_6).visibility
        )
    }

    @Test
    fun `小组件主题设置尊重应用内模式并跟随系统`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val lightContext = baseContext.withNightMode(dark = false)
        val darkContext = baseContext.withNightMode(dark = true)

        assertEquals(WeeklyWidgetTheme.LIGHT, resolveWeeklyWidgetTheme(lightContext, 0))
        assertEquals(WeeklyWidgetTheme.DARK, resolveWeeklyWidgetTheme(darkContext, 0))
        assertEquals(WeeklyWidgetTheme.LIGHT, resolveWeeklyWidgetTheme(darkContext, 1))
        assertEquals(WeeklyWidgetTheme.DARK, resolveWeeklyWidgetTheme(lightContext, 2))
    }

    @Test
    fun `浅色和深色主题均显式绑定背景、文字颜色与班次透明度`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val lightContext = baseContext.withNightMode(dark = false)
        val darkContext = baseContext.withNightMode(dark = true)

        // 显式浅色主题必须覆盖系统深色资源，显式深色主题也必须覆盖系统浅色资源。
        assertThemeRendering(
            context = darkContext,
            theme = WeeklyWidgetTheme.LIGHT,
            expectedBackground = 0xFFFFFFFF.toInt(),
            expectedTodayBackground = 0x1F2196F3,
            expectedEmptySlot = 0xFFF1F4F9.toInt(),
            expectedPrimaryText = 0xDE000000.toInt(),
            expectedSecondaryText = 0x99000000.toInt(),
            expectedShiftSlotAlpha = 0.16f
        )
        assertThemeRendering(
            context = lightContext,
            theme = WeeklyWidgetTheme.DARK,
            expectedBackground = 0xFF1E1E1E.toInt(),
            expectedTodayBackground = 0x3364B5F6,
            expectedEmptySlot = 0xFF2D2D2D.toInt(),
            expectedPrimaryText = 0xDEFFFFFF.toInt(),
            expectedSecondaryText = 0x99FFFFFF.toInt(),
            expectedShiftSlotAlpha = 0.34f
        )
    }

    @Test
    fun `所有预设班次颜色分别绑定且不串色`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monday = LocalDate.of(2026, 12, 14)
        val palette = listOf(
            0xFF4CAF50.toInt(),
            0xFF2196F3.toInt(),
            0xFFFF9800.toInt(),
            0xFF9C27B0.toInt(),
            0xFFF44336.toInt(),
            0xFF00BCD4.toInt(),
            0xFF795548.toInt(),
            0xFF607D8B.toInt()
        )
        val days = (0..6).map { index ->
            WidgetDay(
                date = monday.plusDays(index.toLong()),
                weekdayLabel = WEEKDAY_LABELS[index],
                dayOfMonth = (14 + index).toString(),
                shifts = listOf(
                    WidgetShift("班A", palette[index % palette.size]),
                    WidgetShift("班B", palette[(index + 1) % palette.size])
                ),
                extraCount = 0,
                isToday = false
            )
        }
        val model = WeeklyScheduleModel(
            rangeStart = monday,
            rangeEnd = monday.plusDays(6),
            rangeLabel = "12月14日 - 12月20日",
            days = days
        )
        val rendered = WeeklyScheduleWidgetRenderer.build(context, model)
            .apply(context, FrameLayout(context))

        DAY_SLOT_BACKGROUND_IDS.forEachIndexed { dayIndex, ids ->
            val first = rendered.findViewById<ImageView>(ids.first)
            val second = rendered.findViewById<ImageView>(ids.second)

            assertSlotColor(first, palette[dayIndex % palette.size])
            assertSlotColor(second, palette[(dayIndex + 1) % palette.size])
            assertEquals(0.16f, first.alpha, 0.0001f)
            assertEquals(0.16f, second.alpha, 0.0001f)
            assertNull(first.colorFilter)
            assertNull(second.colorFilter)
        }
    }

    private fun assertThemeRendering(
        context: Context,
        theme: WeeklyWidgetTheme,
        expectedBackground: Int,
        expectedTodayBackground: Int,
        expectedEmptySlot: Int,
        expectedPrimaryText: Int,
        expectedSecondaryText: Int,
        expectedShiftSlotAlpha: Float
    ) {
        val monday = LocalDate.of(2026, 12, 14)
        val days = (0..6).map { index ->
            WidgetDay(
                date = monday.plusDays(index.toLong()),
                weekdayLabel = WEEKDAY_LABELS[index],
                dayOfMonth = (14 + index).toString(),
                shifts = if (index == 2) {
                    listOf(WidgetShift("门诊早班", 0xFF4CAF50.toInt()))
                } else {
                    emptyList()
                },
                extraCount = if (index == 2) 1 else 0,
                isToday = index == 2
            )
        }
        val model = WeeklyScheduleModel(
            rangeStart = monday,
            rangeEnd = monday.plusDays(6),
            rangeLabel = "12月14日 - 12月20日",
            days = days
        )
        val rendered = WeeklyScheduleWidgetRenderer.build(
            context,
            model,
            WeeklyWidgetLayout.FULL,
            theme
        ).apply(context, FrameLayout(context))

        assertBackgroundColor(
            rendered.findViewById<View>(R.id.widget_root),
            expectedBackground
        )
        assertEquals(
            expectedPrimaryText,
            rendered.findViewById<TextView>(R.id.widget_title).currentTextColor
        )
        assertEquals(
            expectedSecondaryText,
            rendered.findViewById<TextView>(R.id.widget_date_range).currentTextColor
        )
        DAY_LABEL_IDS.forEach { labelId ->
            assertEquals(
                expectedPrimaryText,
                rendered.findViewById<TextView>(labelId).currentTextColor
            )
        }
        assertBackgroundColor(
            rendered.findViewById<View>(R.id.widget_day_row_2),
            expectedTodayBackground
        )
        assertEquals(
            Color.TRANSPARENT,
            (rendered.findViewById<View>(R.id.widget_day_row_0).background as GradientDrawable)
                .color?.defaultColor
        )
        assertEquals(
            expectedSecondaryText,
            rendered.findViewById<TextView>(R.id.widget_empty_0).currentTextColor
        )
        assertEquals(
            expectedSecondaryText,
            rendered.findViewById<TextView>(R.id.widget_overflow_2).currentTextColor
        )

        val emptySlot = rendered.findViewById<ImageView>(R.id.widget_slot_1_bg_0)
        assertSlotColor(emptySlot, expectedEmptySlot)
        assertEquals(1f, emptySlot.alpha, 0.0001f)

        val shiftBackground = rendered.findViewById<ImageView>(R.id.widget_slot_1_bg_2)
        assertSlotColor(shiftBackground, 0xFF4CAF50.toInt())
        assertEquals(expectedShiftSlotAlpha, shiftBackground.alpha, 0.0001f)
        assertEquals(
            expectedPrimaryText,
            rendered.findViewById<TextView>(R.id.widget_slot_1_text_2).currentTextColor
        )
    }

    private fun assertBackgroundColor(view: View, expected: Int) {
        val drawable = view.background as GradientDrawable
        assertEquals(expected, drawable.color?.defaultColor)
    }

    private fun assertSlotColor(imageView: ImageView, expected: Int) {
        val drawable = imageView.drawable as GradientDrawable
        assertEquals(expected, drawable.color?.defaultColor)
    }

    private fun Context.withNightMode(dark: Boolean): Context {
        val config = Configuration(resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        return createConfigurationContext(config)
    }

    private fun shift(
        date: LocalDate,
        type: ShiftTypeEntity,
        startTime: String,
        id: Long
    ) = ShiftEntity(
        id = id,
        date = date.toString(),
        shiftTypeId = type.id,
        startTime = startTime,
        endTime = type.endTime
    )

    private companion object {
        val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

        val DAY_LABEL_IDS = listOf(
            R.id.widget_day_label_0,
            R.id.widget_day_label_1,
            R.id.widget_day_label_2,
            R.id.widget_day_label_3,
            R.id.widget_day_label_4,
            R.id.widget_day_label_5,
            R.id.widget_day_label_6
        )

        val DAY_ROW_IDS = listOf(
            R.id.widget_day_row_0,
            R.id.widget_day_row_1,
            R.id.widget_day_row_2,
            R.id.widget_day_row_3,
            R.id.widget_day_row_4,
            R.id.widget_day_row_5,
            R.id.widget_day_row_6
        )

        val DAY_SLOT_BACKGROUND_IDS = listOf(
            R.id.widget_slot_1_bg_0 to R.id.widget_slot_2_bg_0,
            R.id.widget_slot_1_bg_1 to R.id.widget_slot_2_bg_1,
            R.id.widget_slot_1_bg_2 to R.id.widget_slot_2_bg_2,
            R.id.widget_slot_1_bg_3 to R.id.widget_slot_2_bg_3,
            R.id.widget_slot_1_bg_4 to R.id.widget_slot_2_bg_4,
            R.id.widget_slot_1_bg_5 to R.id.widget_slot_2_bg_5,
            R.id.widget_slot_1_bg_6 to R.id.widget_slot_2_bg_6
        )
    }
}
