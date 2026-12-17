package com.schedule.assistant.ui.home

import com.schedule.assistant.core.WEEKDAY_LABELS
import com.schedule.assistant.data.db.entity.ShiftEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** 日历支持的三种展示粒度。 */
enum class CalendarViewMode(val label: String) {
    MONTH("月"),
    WEEK("周"),
    DAY("日")
}

/** 某个视图下的一个完整日期周期：月、周（周一至周日）或单日。 */
data class CalendarPeriod(
    val mode: CalendarViewMode,
    val anchorDate: LocalDate,
    val startDate: LocalDate,
    val endDate: LocalDate
) {
    val title: String
        get() = CalendarPeriods.title(mode, anchorDate)
}

/** 日历周期与顶部标题/翻页的纯逻辑，便于单元测试。 */
object CalendarPeriods {

    fun of(mode: CalendarViewMode, date: LocalDate): CalendarPeriod = when (mode) {
        CalendarViewMode.MONTH -> {
            val month = YearMonth.from(date)
            CalendarPeriod(mode, date, month.atDay(1), month.atEndOfMonth())
        }

        CalendarViewMode.WEEK -> {
            val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            CalendarPeriod(mode, date, monday, monday.plusDays(6))
        }

        CalendarViewMode.DAY -> CalendarPeriod(mode, date, date, date)
    }

    fun navigated(mode: CalendarViewMode, date: LocalDate, periods: Int): LocalDate = when (mode) {
        CalendarViewMode.MONTH -> date.plusMonths(periods.toLong())
        CalendarViewMode.WEEK -> date.plusWeeks(periods.toLong())
        CalendarViewMode.DAY -> date.plusDays(periods.toLong())
    }

    /** 当前周期包含的全部日期（月视图为整月，周视图为周一至周日，日视图为当天）。 */
    fun dates(period: CalendarPeriod): List<LocalDate> {
        val dayCount = ChronoUnit.DAYS.between(period.startDate, period.endDate).toInt()
        return (0..dayCount).map { offset -> period.startDate.plusDays(offset.toLong()) }
    }

    /**
     * 查询范围向左右各扩一个周期，供横向滑动时预渲染相邻页面。
     *
     * 月历固定展示 42 格，因此相邻月份的网格会跨到更远的日期；这里按完整网格边界
     * 计算范围，避免相邻页里跨月格子的班次因为查询不到而消失。
     */
    fun expandedRange(mode: CalendarViewMode, date: LocalDate): Pair<LocalDate, LocalDate> {
        return when (mode) {
            CalendarViewMode.MONTH -> {
                val month = YearMonth.from(date)
                val previousGridStart = monthGridStart(month.minusMonths(1))
                val nextGridEnd = monthGridStart(month.plusMonths(1)).plusDays(41)
                previousGridStart to nextGridEnd
            }

            CalendarViewMode.WEEK -> {
                val current = of(mode, date)
                current.startDate.minusWeeks(1) to current.endDate.plusWeeks(1)
            }

            CalendarViewMode.DAY -> date.minusDays(1) to date.plusDays(1)
        }
    }

    private fun monthGridStart(month: YearMonth): LocalDate {
        val first = month.atDay(1)
        return first.minusDays((first.dayOfWeek.value - 1).toLong())
    }

    fun title(mode: CalendarViewMode, date: LocalDate): String {
        val period = of(mode, date)
        return when (mode) {
            CalendarViewMode.MONTH -> {
                val month = YearMonth.from(date)
                "${month.year} 年 ${month.monthValue} 月"
            }

            CalendarViewMode.WEEK -> {
                val start = period.startDate
                val end = period.endDate
                when {
                    start.year != end.year ->
                        "${start.year} 年 ${start.monthValue} 月 ${start.dayOfMonth} 日 - " +
                            "${end.year} 年 ${end.monthValue} 月 ${end.dayOfMonth} 日"

                    start.monthValue == end.monthValue ->
                        "${start.year} 年 ${start.monthValue} 月 ${start.dayOfMonth} 日 - ${end.dayOfMonth} 日"

                    else ->
                        "${start.year} 年 ${start.monthValue} 月 ${start.dayOfMonth} 日 - " +
                            "${end.monthValue} 月 ${end.dayOfMonth} 日"
                }
            }

            CalendarViewMode.DAY ->
                "${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日 · " +
                    "周${WEEKDAY_LABELS[date.dayOfWeek.value - 1]}"
        }
    }
}

/**
 * 把横向 Pager 的页号映射到稳定的日期周期。
 *
 * 使用固定原点而不是"三页居中后重置"，因此可以从左/右任意滑动，
 * 不会在翻页结束后跳回中间页。
 */
object CalendarPager {
    private val ORIGIN_MONTH = YearMonth.of(2000, 1)
    private val ORIGIN_WEEK = LocalDate.of(2000, 1, 3) // 周一
    private val ORIGIN_DAY = LocalDate.of(2000, 1, 1)

    private const val MONTH_CENTER = 10_000
    private const val MONTH_COUNT = 20_001
    private const val WEEK_CENTER = 10_000
    private const val WEEK_COUNT = 20_001
    private const val DAY_CENTER = 40_000
    private const val DAY_COUNT = 80_001

    fun center(mode: CalendarViewMode): Int = when (mode) {
        CalendarViewMode.MONTH -> MONTH_CENTER
        CalendarViewMode.WEEK -> WEEK_CENTER
        CalendarViewMode.DAY -> DAY_CENTER
    }

    fun pageCount(mode: CalendarViewMode): Int = when (mode) {
        CalendarViewMode.MONTH -> MONTH_COUNT
        CalendarViewMode.WEEK -> WEEK_COUNT
        CalendarViewMode.DAY -> DAY_COUNT
    }

    fun pageFor(mode: CalendarViewMode, date: LocalDate): Int {
        val raw = when (mode) {
            CalendarViewMode.MONTH -> {
                val target = YearMonth.from(date)
                MONTH_CENTER + ChronoUnit.MONTHS.between(ORIGIN_MONTH, target).toInt()
            }

            CalendarViewMode.WEEK -> {
                val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val weeks = ChronoUnit.DAYS.between(ORIGIN_WEEK, monday) / 7
                WEEK_CENTER + weeks.toInt()
            }

            CalendarViewMode.DAY ->
                DAY_CENTER + ChronoUnit.DAYS.between(ORIGIN_DAY, date).toInt()
        }
        return raw.coerceIn(0, pageCount(mode) - 1)
    }

    /**
     * 滑动到目标页后，保持当前视图周期内的"日"位置：
     * - 月视图按月份增减，月末自动落到目标月最后一天；
     * - 周视图整体平移 7 天；
     * - 日视图平移 1 天。
     */
    fun dateForPage(mode: CalendarViewMode, page: Int, currentAnchor: LocalDate): LocalDate {
        val period = CalendarPeriods.of(mode, currentAnchor)
        return when (mode) {
            CalendarViewMode.MONTH -> {
                val targetMonth = ORIGIN_MONTH.plusMonths((page - MONTH_CENTER).toLong())
                val months = ChronoUnit.MONTHS.between(YearMonth.from(period.anchorDate), targetMonth)
                period.anchorDate.plusMonths(months)
            }

            CalendarViewMode.WEEK -> {
                val targetMonday = ORIGIN_WEEK.plusWeeks((page - WEEK_CENTER).toLong())
                val weeks = ChronoUnit.DAYS.between(period.startDate, targetMonday) / 7
                period.anchorDate.plusWeeks(weeks)
            }

            CalendarViewMode.DAY -> {
                val targetDate = ORIGIN_DAY.plusDays((page - DAY_CENTER).toLong())
                val days = ChronoUnit.DAYS.between(period.anchorDate, targetDate)
                period.anchorDate.plusDays(days)
            }
        }
    }
}

/** 一次批量操作前的快照，用于撤销；shifts 保留原始主键，恢复后提醒 requestCode 也保持稳定。 */
data class BatchUndoSnapshot(
    val dates: Set<String>,
    val shifts: List<ShiftEntity>,
    val message: String
)
