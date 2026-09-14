package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RotationSchedulerTest {

    private val day = ShiftTypeEntity(id = 1, name = "早班", startTime = "08:00", endTime = "18:00")
    private val night = ShiftTypeEntity(id = 2, name = "夜班", startTime = "20:00", endTime = "08:00")
    private val rest = ShiftTypeEntity(id = 3, name = "休息", startTime = "-", endTime = "-")
    private val types = listOf(day, night, rest)

    /** 白白夜夜休休 */
    private val pattern = RotationPatternEntity(
        id = 1,
        name = "白白夜夜休休",
        sequence = listOf(1L, 1L, 2L, 2L, 3L, 3L),
        anchorDate = "2026-09-01"
    )

    @Test
    fun `周期下标计算正确`() {
        val anchor = LocalDate.parse("2026-09-01")
        assertEquals(0, RotationScheduler.indexInCycle(anchor, anchor, 6))
        assertEquals(2, RotationScheduler.indexInCycle(anchor.plusDays(2), anchor, 6))
        assertEquals(0, RotationScheduler.indexInCycle(anchor.plusDays(6), anchor, 6))
        // 锚点之前也要能正确回推（负数取模）
        assertEquals(5, RotationScheduler.indexInCycle(anchor.minusDays(1), anchor, 6))
    }

    @Test
    fun `白白夜夜休休按周期铺满 12 天`() {
        val plan = RotationScheduler.generate(
            start = LocalDate.parse("2026-09-01"),
            end = LocalDate.parse("2026-09-12"),
            pattern = pattern,
            types = types
        )
        assertEquals(12, plan.shifts.size)
        val byDate = plan.shifts.associateBy { it.date }
        assertEquals(1L, byDate["2026-09-01"]!!.shiftTypeId) // 白
        assertEquals(1L, byDate["2026-09-02"]!!.shiftTypeId) // 白
        assertEquals(2L, byDate["2026-09-03"]!!.shiftTypeId) // 夜
        assertEquals(2L, byDate["2026-09-04"]!!.shiftTypeId) // 夜
        assertEquals(3L, byDate["2026-09-05"]!!.shiftTypeId) // 休
        assertEquals(3L, byDate["2026-09-06"]!!.shiftTypeId) // 休
        assertEquals(1L, byDate["2026-09-07"]!!.shiftTypeId) // 进入第二轮
    }

    @Test
    fun `锚点之前开始的区间也能对上周期`() {
        val plan = RotationScheduler.generate(
            start = LocalDate.parse("2026-08-31"), // 锚点前一天 → 周期第 6 天（休息）
            end = LocalDate.parse("2026-08-31"),
            pattern = pattern,
            types = types
        )
        assertEquals(1, plan.shifts.size)
        assertEquals(3L, plan.shifts.first().shiftTypeId)
    }

    @Test
    fun `跳过法定节假日但不跳过调休上班日`() {
        val plan = RotationScheduler.generate(
            start = LocalDate.parse("2026-10-01"),
            end = LocalDate.parse("2026-10-10"),
            pattern = RotationPatternEntity(
                name = "常白班",
                sequence = listOf(1L, 1L, 1L, 1L, 1L, 1L, 1L), // 每天都排
                anchorDate = "2026-10-01"
            ),
            types = types,
            skipHolidays = true,
            holidayCheck = { HolidayCalendar.isHoliday(it) }
        )
        // 10/1-10/7 是国庆假期（7 天被跳过），10/10 是调休上班日（要排）
        assertEquals(7, plan.skippedHolidays)
        assertEquals(3, plan.shifts.size) // 10/8、10/9、10/10
        assertTrue(plan.shifts.any { it.date == "2026-10-10" })
    }

    @Test
    fun `不跳节假日时全部生成`() {
        val plan = RotationScheduler.generate(
            start = LocalDate.parse("2026-10-01"),
            end = LocalDate.parse("2026-10-07"),
            pattern = RotationPatternEntity(
                name = "常白班",
                sequence = listOf(1L),
                anchorDate = "2026-10-01"
            ),
            types = types,
            skipHolidays = false
        )
        assertEquals(0, plan.skippedHolidays)
        assertEquals(7, plan.shifts.size)
    }

    @Test
    fun `序列中的空位表示不排班`() {
        val plan = RotationScheduler.generate(
            start = LocalDate.parse("2026-09-01"),
            end = LocalDate.parse("2026-09-04"),
            pattern = RotationPatternEntity(
                name = "隔天班",
                sequence = listOf(1L, null),
                anchorDate = "2026-09-01"
            ),
            types = types
        )
        assertEquals(2, plan.shifts.size)
        assertEquals(listOf("2026-09-01", "2026-09-03"), plan.shifts.map { it.date })
    }

    @Test
    fun `区间超过上限或倒置时拒绝生成`() {
        val tooLong = RotationScheduler.generate(
            start = LocalDate.parse("2026-01-01"),
            end = LocalDate.parse("2026-12-31"),
            pattern = pattern,
            types = types
        )
        assertTrue(tooLong.shifts.isEmpty())

        val reversed = RotationScheduler.generate(
            start = LocalDate.parse("2026-09-10"),
            end = LocalDate.parse("2026-09-01"),
            pattern = pattern,
            types = types
        )
        assertTrue(reversed.shifts.isEmpty())
    }

    @Test
    fun `内置预设能把名称映射成班次类型 id`() {
        val presets = RotationScheduler.PRESETS
        assertTrue(presets.any { it.name == "白白夜夜休休" })
        val ids = RotationScheduler.mapPresetToIds(presets.first { it.name == "做二休二" }, types)
        assertEquals(listOf(1L, 1L, 3L, 3L), ids)
    }
}
