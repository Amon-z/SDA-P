package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BatchSchedulerTest {

    private val day = ShiftTypeEntity(id = 1, name = "早班", startTime = "08:00", endTime = "18:00")
    private val night = ShiftTypeEntity(id = 2, name = "夜班", startTime = "20:00", endTime = "08:00")
    private val rest = ShiftTypeEntity(id = 3, name = "休息", startTime = "-", endTime = "-")
    private val types = listOf(day, night, rest)

    /** 周一~周五早班，周末休息 */
    private val weekdayPattern = listOf(1L, 1L, 1L, 1L, 1L, 3L, 3L)

    @Test
    fun `按周模板铺满整月`() {
        // 2026-09-01 是周二，共 30 天
        val shifts = BatchScheduler.generate(
            start = LocalDate.parse("2026-09-01"),
            end = LocalDate.parse("2026-09-30"),
            pattern = weekdayPattern,
            types = types
        )
        assertEquals(30, shifts.size)
        // 9/1 周二 → 早班；9/5 周六 → 休息
        assertEquals(1L, shifts.first { it.date == "2026-09-01" }.shiftTypeId)
        assertEquals("08:00", shifts.first { it.date == "2026-09-01" }.startTime)
        assertEquals(3L, shifts.first { it.date == "2026-09-05" }.shiftTypeId)
    }

    @Test
    fun `未选班次的星期不会生成记录`() {
        val pattern = listOf(1L, 1L, 1L, 1L, 1L, null, null)
        val shifts = BatchScheduler.generate(
            start = LocalDate.parse("2026-09-01"),
            end = LocalDate.parse("2026-09-30"),
            pattern = pattern,
            types = types
        )
        // 9 月共 22 个工作日
        assertEquals(22, shifts.size)
        assertTrue(shifts.none { LocalDate.parse(it.date).dayOfWeek.value >= 6 })
    }

    @Test
    fun `区间超过三个月上限时拒绝生成`() {
        val shifts = BatchScheduler.generate(
            start = LocalDate.parse("2026-01-01"),
            end = LocalDate.parse("2026-12-31"),
            pattern = weekdayPattern,
            types = types
        )
        assertTrue(shifts.isEmpty())
    }

    @Test
    fun `结束日期早于开始日期时拒绝生成`() {
        val shifts = BatchScheduler.generate(
            start = LocalDate.parse("2026-09-30"),
            end = LocalDate.parse("2026-09-01"),
            pattern = weekdayPattern,
            types = types
        )
        assertTrue(shifts.isEmpty())
    }

    @Test
    fun `模板长度不是 7 时拒绝生成`() {
        val shifts = BatchScheduler.generate(
            start = LocalDate.parse("2026-09-01"),
            end = LocalDate.parse("2026-09-30"),
            pattern = listOf(1L, 1L),
            types = types
        )
        assertTrue(shifts.isEmpty())
    }

    @Test
    fun `恰好三个月能被接受`() {
        val shifts = BatchScheduler.generate(
            start = LocalDate.parse("2026-09-01"),
            end = LocalDate.parse("2026-11-30"), // 91 天
            pattern = weekdayPattern,
            types = types
        )
        assertEquals(91, shifts.size)
    }

    @Test
    fun `天数计算使用总天数而不是月份分量`() {
        // 这条用例守住一个真实 bug：用 LocalDate.until().days 会把 11 个月算成 30 天
        assertEquals(365, BatchScheduler.dayCount(
            LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31")
        ))
        assertEquals(91, BatchScheduler.dayCount(
            LocalDate.parse("2026-09-01"), LocalDate.parse("2026-11-30")
        ))
        assertEquals(1, BatchScheduler.dayCount(
            LocalDate.parse("2026-09-01"), LocalDate.parse("2026-09-01")
        ))
        assertEquals(0, BatchScheduler.dayCount(
            LocalDate.parse("2026-09-02"), LocalDate.parse("2026-09-01")
        ))
    }

    @Test
    fun `预览统计与生成结果一致`() {
        val start = LocalDate.parse("2026-09-01")
        val end = LocalDate.parse("2026-09-30")
        val counts = BatchScheduler.previewCounts(start, end, weekdayPattern)
        val shifts = BatchScheduler.generate(start, end, weekdayPattern, types)
        counts.forEach { (weekdayIndex, count) ->
            val actual = shifts.count { LocalDate.parse(it.date).dayOfWeek.value - 1 == weekdayIndex }
            assertEquals(count, actual)
        }
    }
}
