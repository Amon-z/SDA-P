package com.schedule.assistant.domain

import com.schedule.assistant.core.WorkHours
import com.schedule.assistant.data.db.entity.ShiftEntity

/** 一次统计的完整结果 */
data class StatsResult(
    /** 排班条数（一天多条时大于天数） */
    val totalShifts: Int,
    /** 有排班的天数（去重后的日期数） */
    val days: Int,
    /** 计入工时的条数 */
    val workedShifts: Int,
    val totalHours: Double,
    val averageHours: Double,
    val longest: ShiftHours?,
    val shortest: ShiftHours?,
    val countByType: Map<Long, Int>,
    val hoursByDate: Map<String, Double>
)

data class ShiftHours(val date: String, val hours: Double)

/**
 * 统计口径：与原版本一致——休息日（不计工时）仍计入班次数量，但不计入平均工时。
 */
object StatsCalculator {

    fun calculate(shifts: List<ShiftEntity>): StatsResult {
        var total = 0.0
        var worked = 0
        var longest: ShiftHours? = null
        var shortest: ShiftHours? = null
        val counts = LinkedHashMap<Long, Int>()
        val byDate = LinkedHashMap<String, Double>()

        shifts.forEach { shift ->
            counts[shift.shiftTypeId] = (counts[shift.shiftTypeId] ?: 0) + 1
            val hours = WorkHours.of(shift.startTime, shift.endTime)
            if (hours <= 0.0) return@forEach
            worked++
            total += hours
            // 一天可能有多条排班（P2），工时需要累加而不是覆盖
            byDate[shift.date] = (byDate[shift.date] ?: 0.0) + hours
            if (longest == null || hours > longest!!.hours) longest = ShiftHours(shift.date, hours)
            if (shortest == null || hours < shortest!!.hours) shortest = ShiftHours(shift.date, hours)
        }

        return StatsResult(
            totalShifts = shifts.size,
            days = shifts.map { it.date }.distinct().size,
            workedShifts = worked,
            totalHours = total,
            averageHours = if (worked == 0) 0.0 else total / worked,
            longest = longest,
            shortest = shortest,
            countByType = counts,
            hoursByDate = byDate
        )
    }
}
