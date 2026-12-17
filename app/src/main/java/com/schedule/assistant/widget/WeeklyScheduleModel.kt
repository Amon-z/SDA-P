package com.schedule.assistant.widget

import com.schedule.assistant.core.WEEKDAY_LABELS
import com.schedule.assistant.core.toKey
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.CycleScheduler
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** 小组件中展示的一条班次（只保留视觉需要的短标签和颜色）。 */
data class WidgetShift(
    val label: String,
    val color: Int
)

/** 小组件中一天的展示数据。 */
data class WidgetDay(
    val date: LocalDate,
    val weekdayLabel: String,
    val dayOfMonth: String,
    /** 最多保留前两条，其余数量放在 extraCount */
    val shifts: List<WidgetShift>,
    val extraCount: Int,
    val isToday: Boolean
)

/** 本周排班的纯数据模型。 */
data class WeeklyScheduleModel(
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val rangeLabel: String,
    val days: List<WidgetDay>
)

/**
 * 把排班数据转换成小组件模型。
 *
 * 一周范围固定按“周一 00:00 ~ 周日 23:59”计算，不依赖系统周起始日设置。
 */
object WeeklyScheduleBuilder {

    const val MAX_VISIBLE_SHIFTS = 2
    private const val FALLBACK_COLOR = 0xFF607D8B.toInt()
    private const val FALLBACK_LABEL = "班"
    private const val REST_LABEL = "休"

    fun weekRange(date: LocalDate): Pair<LocalDate, LocalDate> {
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday to monday.plusDays(6)
    }

    fun build(
        today: LocalDate,
        shifts: List<ShiftEntity>,
        types: List<ShiftTypeEntity>
    ): WeeklyScheduleModel {
        val (weekStart, weekEnd) = weekRange(today)
        val shiftsByDate = shifts.groupBy { it.date }
        val typesById = types.associateBy { it.id }

        val days = (0L..6L).map { offset ->
            val date = weekStart.plusDays(offset)
            val dayShifts = shiftsByDate[date.toKey()].orEmpty().sortedWith(
                compareBy<ShiftEntity> { sortableStartTime(it.startTime) }
                    .thenBy { it.id }
            )
            val visibleShifts = dayShifts.take(MAX_VISIBLE_SHIFTS).map { shift ->
                toWidgetShift(shift, typesById[shift.shiftTypeId])
            }
            WidgetDay(
                date = date,
                weekdayLabel = WEEKDAY_LABELS[date.dayOfWeek.value - 1],
                dayOfMonth = date.dayOfMonth.toString(),
                shifts = visibleShifts,
                extraCount = (dayShifts.size - MAX_VISIBLE_SHIFTS).coerceAtLeast(0),
                isToday = date == today
            )
        }

        return WeeklyScheduleModel(
            weekStart = weekStart,
            weekEnd = weekEnd,
            rangeLabel = formatRange(weekStart, weekEnd),
            days = days
        )
    }

    private fun toWidgetShift(
        shift: ShiftEntity,
        type: ShiftTypeEntity?
    ): WidgetShift {
        if (type == null) {
            return WidgetShift(label = FALLBACK_LABEL, color = FALLBACK_COLOR)
        }
        val isRest = !CycleScheduler.isWorkType(type) || type.name.contains("休息")
        val label = if (isRest) {
            REST_LABEL
        } else {
            type.name.trim().ifBlank { FALLBACK_LABEL }
        }
        return WidgetShift(label = label, color = type.color)
    }

    private fun sortableStartTime(startTime: String): String =
        if (startTime.isBlank() || startTime == "-") "99:99" else startTime

    private fun formatRange(start: LocalDate, end: LocalDate): String =
        if (start.year == end.year) {
            "${start.monthValue}月${start.dayOfMonth}日 - ${end.monthValue}月${end.dayOfMonth}日"
        } else {
            "${start.year}年${start.monthValue}月${start.dayOfMonth}日 - " +
                "${end.year}年${end.monthValue}月${end.dayOfMonth}日"
        }
}
