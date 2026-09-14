package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 批量排班：按"周一~周日各排什么班"的周模板，一次铺满整个日期区间。
 *
 * 与手动排班保持一致的口径：同一天只保留一条记录；生成前会清空区间内已有排班（整段覆盖）。
 */
object BatchScheduler {

    /** 单次批量排班允许的最大天数（约 3 个月） */
    const val MAX_DAYS = 92

    /**
     * 闭区间天数。
     * 注意：必须用 ChronoUnit 计算总天数——LocalDate.until() 返回的是 Period，
     * 它的 days 只是"日"分量（例如跨 11 个月会得到 30），拿来做上限判断会失效。
     */
    fun dayCount(start: LocalDate, end: LocalDate): Int =
        if (end.isBefore(start)) 0 else (ChronoUnit.DAYS.between(start, end) + 1).toInt()

    /**
     * @param pattern 长度必须为 7，索引 0 = 周一 … 6 = 周日；值为班次类型 id，null 表示当天不排班
     */
    fun generate(
        start: LocalDate,
        end: LocalDate,
        pattern: List<Long?>,
        types: List<ShiftTypeEntity>
    ): List<ShiftEntity> {
        if (pattern.size != 7) return emptyList()
        if (end.isBefore(start)) return emptyList()
        if (dayCount(start, end) > MAX_DAYS) return emptyList()

        val typeById = types.associateBy { it.id }
        val result = mutableListOf<ShiftEntity>()
        var date = start
        while (!date.isAfter(end)) {
            val typeId = pattern[date.dayOfWeek.value - 1]
            val type = typeId?.let { typeById[it] }
            if (type != null) {
                result += ShiftEntity(
                    id = 0,
                    date = date.toString(),
                    shiftTypeId = type.id,
                    startTime = type.startTime,
                    endTime = type.endTime,
                    note = "",
                    updatedAt = System.currentTimeMillis()
                )
            }
            date = date.plusDays(1)
        }
        return result
    }

    /** 统计某个周模板在区间内会排多少天（用于界面预览） */
    fun previewCounts(
        start: LocalDate,
        end: LocalDate,
        pattern: List<Long?>
    ): Map<Int, Int> {
        if (pattern.size != 7 || end.isBefore(start)) return emptyMap()
        val counts = mutableMapOf<Int, Int>()
        var date = start
        while (!date.isAfter(end)) {
            val index = date.dayOfWeek.value - 1
            if (pattern[index] != null) counts[index] = (counts[index] ?: 0) + 1
            date = date.plusDays(1)
        }
        return counts
    }
}
