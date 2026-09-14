package com.schedule.assistant.domain

import com.schedule.assistant.core.WorkHours
import com.schedule.assistant.data.db.entity.ShiftEntity
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 工作强度分析结果 */
data class IntensityReport(
    /** 统计区间内的上班天数（不计工时的班次不算上班） */
    val workDays: Int,
    /** 休息天数 */
    val restDays: Int,
    /** 最长连续上班天数 */
    val longestWorkStreak: Int,
    /** 区间末尾的连续上班天数（"已经连上了几天"） */
    val currentWorkStreak: Int,
    /** 夜班天数 */
    val nightShiftDays: Int,
    /** 最长连续夜班天数 */
    val longestNightStreak: Int,
    /** 两次上班之间的最短休息时长（小时），数据不足时为 null */
    val shortestRestHours: Double?
) {
    /** 连续上班达到这个天数就值得提醒一下 */
    val isWorkStreakWarning: Boolean get() = longestWorkStreak >= 6

    /** 连续夜班达到这个天数就给个提示 */
    val isNightStreakWarning: Boolean get() = longestNightStreak >= 3
}

/**
 * 工作强度分析（纯逻辑）。
 *
 * 判定口径：
 * - **上班日**：当天有至少一条"计入工时"的排班（休息类型的班次不算上班）
 * - **夜班**：计入工时，且开始时间 ≥ 18:00 或跨天（结束时间不晚于开始时间）
 * - **休息间隔**：相邻两次上班，上一次结束到下一次开始之间的时长
 */
object IntensityAnalyzer {

    fun analyze(
        shifts: List<ShiftEntity>,
        from: LocalDate,
        to: LocalDate
    ): IntensityReport {
        if (to.isBefore(from)) {
            return IntensityReport(0, 0, 0, 0, 0, 0, null)
        }

        val byDate = shifts.groupBy { it.date }
        val workDates = mutableListOf<LocalDate>()
        val nightDates = mutableListOf<LocalDate>()

        var date = from
        while (!date.isAfter(to)) {
            val dayShifts = byDate[date.toString()].orEmpty()
            val worked = dayShifts.filter { WorkHours.of(it.startTime, it.endTime) > 0 }
            if (worked.isNotEmpty()) {
                workDates += date
                if (worked.any { isNightShift(it) }) nightDates += date
            }
            date = date.plusDays(1)
        }

        val totalDays = from.until(to).days.toInt() + 1
        return IntensityReport(
            workDays = workDates.size,
            restDays = totalDays - workDates.size,
            longestWorkStreak = longestStreak(workDates),
            currentWorkStreak = trailingStreak(workDates, to),
            nightShiftDays = nightDates.size,
            longestNightStreak = longestStreak(nightDates),
            shortestRestHours = shortestRestHours(shifts)
        )
    }

    /** 夜班判定：18:00 之后开始，或者跨天（结束时间不晚于开始时间） */
    fun isNightShift(shift: ShiftEntity): Boolean {
        val start = shift.startTime
        val end = shift.endTime
        if (WorkHours.of(start, end) <= 0) return false
        val startTime = runCatching { LocalTime.parse(start) }.getOrNull() ?: return false
        val endTime = runCatching { LocalTime.parse(end) }.getOrNull() ?: return false
        return startTime.hour >= 18 || !endTime.isAfter(startTime)
    }

    /** 最长的连续天数（输入的日期列表需已升序） */
    private fun longestStreak(dates: List<LocalDate>): Int {
        if (dates.isEmpty()) return 0
        var best = 1
        var current = 1
        for (i in 1 until dates.size) {
            current = if (dates[i] == dates[i - 1].plusDays(1)) current + 1 else 1
            if (current > best) best = current
        }
        return best
    }

    /** 截止到 to 这一天，末尾连续上班了几天 */
    private fun trailingStreak(workDates: List<LocalDate>, to: LocalDate): Int {
        var streak = 0
        var day = to
        val set = workDates.toHashSet()
        while (set.contains(day)) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    /** 相邻两次上班之间的最短休息时长 */
    private fun shortestRestHours(shifts: List<ShiftEntity>): Double? {
        val intervals = shifts.mapNotNull { shift ->
            val start = parseDateTime(shift) ?: return@mapNotNull null
            val end = parseEndDateTime(shift) ?: return@mapNotNull null
            start to end
        }.sortedBy { it.first }

        if (intervals.size < 2) return null
        var minGap: Double? = null
        for (i in 1 until intervals.size) {
            val gap = Duration.between(intervals[i - 1].second, intervals[i].first).toMinutes() / 60.0
            if (gap >= 0 && (minGap == null || gap < minGap)) minGap = gap
        }
        return minGap
    }

    private fun parseDateTime(shift: ShiftEntity): LocalDateTime? {
        if (WorkHours.of(shift.startTime, shift.endTime) <= 0) return null
        val day = runCatching { LocalDate.parse(shift.date) }.getOrNull() ?: return null
        val time = runCatching { LocalTime.parse(shift.startTime) }.getOrNull() ?: return null
        return LocalDateTime.of(day, time)
    }

    private fun parseEndDateTime(shift: ShiftEntity): LocalDateTime? {
        val start = parseDateTime(shift) ?: return null
        val time = runCatching { LocalTime.parse(shift.endTime) }.getOrNull() ?: return null
        var end = LocalDateTime.of(start.toLocalDate(), time)
        if (!end.isAfter(start)) end = end.plusDays(1) // 跨天
        return end
    }
}
