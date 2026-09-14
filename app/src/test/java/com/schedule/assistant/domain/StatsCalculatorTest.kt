package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.ShiftEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsCalculatorTest {

    private fun shift(date: String, typeId: Long, start: String, end: String) =
        ShiftEntity(id = 0, date = date, shiftTypeId = typeId, startTime = start, endTime = end)

    @Test
    fun `休息日计入班次数量但不计入工时`() {
        val result = StatsCalculator.calculate(
            listOf(
                shift("2026-09-01", 1, "08:00", "18:00"),   // 10 小时
                shift("2026-09-02", 2, "20:00", "08:00"),   // 12 小时
                shift("2026-09-03", 3, "-", "-")            // 休息
            )
        )
        assertEquals(3, result.totalShifts)
        assertEquals(2, result.workedShifts)
        assertEquals(22.0, result.totalHours, 0.001)
        assertEquals(11.0, result.averageHours, 0.001)
        assertEquals(3, result.countByType.size)
        assertEquals("2026-09-02", result.longest?.date)
        assertEquals("2026-09-01", result.shortest?.date)
    }

    @Test
    fun `同类型多次排班按类型累加`() {
        val result = StatsCalculator.calculate(
            listOf(
                shift("2026-09-01", 1, "08:00", "18:00"),
                shift("2026-09-04", 1, "08:00", "18:00")
            )
        )
        assertEquals(2, result.countByType[1L])
        assertEquals(20.0, result.totalHours, 0.001)
    }

    @Test
    fun `空数据返回零值而不是崩溃`() {
        val result = StatsCalculator.calculate(emptyList())
        assertEquals(0, result.totalShifts)
        assertEquals(0.0, result.totalHours, 0.001)
        assertEquals(0.0, result.averageHours, 0.001)
        assertEquals(null, result.longest)
    }
}
