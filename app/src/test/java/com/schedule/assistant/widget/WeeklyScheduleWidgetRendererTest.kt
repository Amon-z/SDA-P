package com.schedule.assistant.widget

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.schedule.assistant.R
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeeklyScheduleWidgetRendererTest {

    @Test
    fun `RemoteViews 按周一到周日绑定班次、空状态和溢出数量`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val today = LocalDate.of(2026, 12, 16)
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
            listOf("周一 14", "周二 15", "周三 16", "周四 17", "周五 18", "周六 19", "周日 20"),
            DAY_LABEL_IDS.map { rendered.findViewById<TextView>(it).text.toString() }
        )
        assertEquals(
            "12月14日 - 12月20日",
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
            Color.WHITE,
            rendered.findViewById<TextView>(R.id.widget_slot_2_text_2).currentTextColor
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
            weekStart = monday,
            weekEnd = monday.plusDays(6),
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
            assertNull(first.colorFilter)
            assertNull(second.colorFilter)
        }
    }

    private fun assertSlotColor(imageView: ImageView, expected: Int) {
        val drawable = imageView.drawable as GradientDrawable
        assertEquals(expected, drawable.color?.defaultColor)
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
