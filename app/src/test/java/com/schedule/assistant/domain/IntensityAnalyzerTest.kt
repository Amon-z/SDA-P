package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.ShiftEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IntensityAnalyzerTest {

    private fun shift(date: String, typeId: Long, start: String, end: String) =
        ShiftEntity(id = 0, date = date, shiftTypeId = typeId, startTime = start, endTime = end)

    @Test
    fun `连续上班六天会被识别为长连班`() {
        val shifts = (1..6).map { shift("2026-09-${"%02d".format(it)}", 1, "08:00", "18:00") }
        val report = IntensityAnalyzer.analyze(
            shifts = shifts,
            from = LocalDate.parse("2026-09-01"),
            to = LocalDate.parse("2026-09-10")
        )
        assertEquals(6, report.workDays)
        assertEquals(4, report.restDays)
        assertEquals(6, report.longestWorkStreak)
        assertTrue(report.isWorkStreakWarning)
    }

    @Test
    fun `休息类型的班次不算上班`() {
        val shifts = listOf(
            shift("2026-09-01", 1, "08:00", "18:00"),
            shift("2026-09-02", 3, "-", "-"), // 休息
            shift("2026-09-03", 1, "08:00", "18:00")
        )
        val report = IntensityAnalyzer.analyze(
            shifts = shifts,
            from = LocalDate.parse("2026-09-01"),
            to = LocalDate.parse("2026-09-03")
        )
        assertEquals(2, report.workDays)
        assertEquals(1, report.restDays)
        assertEquals(1, report.longestWorkStreak)
    }

    @Test
    fun `夜班判定包含跨天与晚间开始`() {
        assertTrue(IntensityAnalyzer.isNightShift(shift("2026-09-01", 2, "20:00", "08:00")))
        assertTrue(IntensityAnalyzer.isNightShift(shift("2026-09-01", 2, "18:30", "23:00")))
        assertFalse(IntensityAnalyzer.isNightShift(shift("2026-09-01", 1, "08:00", "18:00")))
        assertFalse(IntensityAnalyzer.isNightShift(shift("2026-09-01", 3, "-", "-")))
    }

    @Test
    fun `连续夜班天数统计正确`() {
        val shifts = listOf(
            shift("2026-09-01", 2, "20:00", "08:00"),
            shift("2026-09-02", 2, "20:00", "08:00"),
            shift("2026-09-03", 2, "20:00", "08:00"),
            shift("2026-09-04", 1, "08:00", "18:00"),
            shift("2026-09-05", 2, "20:00", "08:00")
        )
        val report = IntensityAnalyzer.analyze(
            shifts = shifts,
            from = LocalDate.parse("2026-09-01"),
            to = LocalDate.parse("2026-09-05")
        )
        assertEquals(4, report.nightShiftDays)
        assertEquals(3, report.longestNightStreak)
        assertTrue(report.isNightStreakWarning)
    }

    @Test
    fun `最短休息间隔按上一次结束到下一次开始计算`() {
        val shifts = listOf(
            shift("2026-09-01", 1, "08:00", "18:00"),
            shift("2026-09-02", 2, "20:00", "08:00") // 次日 20:00 开始 → 间隔 26 小时
        )
        val report = IntensityAnalyzer.analyze(
            shifts = shifts,
            from = LocalDate.parse("2026-09-01"),
            to = LocalDate.parse("2026-09-02")
        )
        assertEquals(26.0, report.shortestRestHours!!, 0.01)
    }

    @Test
    fun `只有一次排班时没有休息间隔`() {
        val report = IntensityAnalyzer.analyze(
            shifts = listOf(shift("2026-09-01", 1, "08:00", "18:00")),
            from = LocalDate.parse("2026-09-01"),
            to = LocalDate.parse("2026-09-01")
        )
        assertNull(report.shortestRestHours)
    }

    @Test
    fun `区间末尾的连班天数单独统计`() {
        val shifts = listOf(
            shift("2026-09-01", 1, "08:00", "18:00"),
            shift("2026-09-09", 1, "08:00", "18:00"),
            shift("2026-09-10", 1, "08:00", "18:00")
        )
        val report = IntensityAnalyzer.analyze(
            shifts = shifts,
            from = LocalDate.parse("2026-09-01"),
            to = LocalDate.parse("2026-09-10")
        )
        assertEquals(2, report.currentWorkStreak)
        assertEquals(2, report.longestWorkStreak)
    }
}
