package com.schedule.assistant.widget

import com.schedule.assistant.core.WEEKDAY_LABELS
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyScheduleBuilderTest {

    private val workType = ShiftTypeEntity(
        id = 1L,
        name = "早班",
        startTime = "08:00",
        endTime = "18:00",
        color = 0xFF4CAF50.toInt()
    )
    private val nightType = ShiftTypeEntity(
        id = 2L,
        name = "夜班",
        startTime = "20:00",
        endTime = "08:00",
        color = 0xFF2196F3.toInt()
    )
    private val restType = ShiftTypeEntity(
        id = 3L,
        name = "休息",
        startTime = "-",
        endTime = "-",
        color = 0xFFFF9800.toInt()
    )

    @Test
    fun `无论今天是周几，都展示前两天、今天和后四天`() {
        val sampleDays = listOf(
            LocalDate.of(2026, 12, 14),
            LocalDate.of(2026, 12, 16),
            LocalDate.of(2026, 12, 20)
        )

        sampleDays.forEach { today ->
            val model = WeeklyScheduleBuilder.build(today, emptyList(), emptyList())
            val expectedDates = (-2L..4L).map { today.plusDays(it) }

            assertEquals(today.minusDays(2), model.rangeStart)
            assertEquals(today.plusDays(4), model.rangeEnd)
            assertEquals(expectedDates, model.days.map { it.date })
            assertEquals(
                expectedDates.map { WEEKDAY_LABELS[it.dayOfWeek.value - 1] },
                model.days.map { it.weekdayLabel }
            )
            assertTrue(model.days[2].isToday)
            assertEquals(1, model.days.count { it.isToday })
        }
    }

    @Test
    fun `跨月和跨年的七天范围文案正确`() {
        val crossYear = WeeklyScheduleBuilder.build(
            LocalDate.of(2026, 12, 31),
            emptyList(),
            emptyList()
        )
        assertEquals("2026年12月29日 - 2027年1月4日", crossYear.rangeLabel)
        assertEquals(LocalDate.of(2026, 12, 29), crossYear.rangeStart)
        assertEquals(LocalDate.of(2027, 1, 4), crossYear.rangeEnd)

        val crossMonth = WeeklyScheduleBuilder.build(
            LocalDate.of(2026, 1, 29),
            emptyList(),
            emptyList()
        )
        assertEquals("1月27日 - 2月2日", crossMonth.rangeLabel)
    }

    @Test
    fun `每天最多展示两条班次，其余数量进入汇总`() {
        val monday = LocalDate.of(2026, 12, 14)
        val shifts = listOf(
            shift(monday, workType, "20:00", id = 1),
            shift(monday, nightType, "08:00", id = 2),
            shift(monday, workType, "12:00", id = 3),
            shift(monday, nightType, "09:00", id = 4)
        )

        val model = WeeklyScheduleBuilder.build(monday, shifts, listOf(workType, nightType))
        val day = model.days[2]

        assertEquals(listOf("夜班", "夜班"), day.shifts.map { it.label })
        assertEquals(2, day.shifts.size)
        assertEquals(2, day.extraCount)
        assertTrue(day.isToday)
    }

    @Test
    fun `班次名称保留完整文本，不再截断为两个字`() {
        val monday = LocalDate.of(2026, 12, 14)
        val customType = ShiftTypeEntity(
            id = 4L,
            name = "门诊早班",
            startTime = "08:00",
            endTime = "18:00",
            color = 0xFF009688.toInt()
        )
        val shifts = listOf(shift(monday, customType, "08:00", id = 1))

        val day = WeeklyScheduleBuilder.build(monday, shifts, listOf(customType)).days[2]

        assertEquals("门诊早班", day.shifts.single().label)
    }

    @Test
    fun `前两天、今天和后四天的零条、一条、两条和更多班次计数正确`() {
        val today = LocalDate.of(2026, 12, 14)
        val shifts = buildList {
            // 今天 +1 为 1 条，+2 为 2 条，+3 为 3 条，+4 为 5 条；前两天和今天为空。
            for (i in 0 until 1) add(shift(today.plusDays(1), workType, "08:00", i.toLong()))
            for (i in 0 until 2) add(shift(today.plusDays(2), workType, "08:00", (10 + i).toLong()))
            for (i in 0 until 3) add(shift(today.plusDays(3), workType, "08:00", (20 + i).toLong()))
            for (i in 0 until 5) add(shift(today.plusDays(4), workType, "08:00", (30 + i).toLong()))
        }

        val days = WeeklyScheduleBuilder.build(today, shifts, listOf(workType)).days
        assertEquals(0, days[0].shifts.size)
        assertEquals(0, days[0].extraCount)
        assertEquals(0, days[1].shifts.size)
        assertEquals(0, days[1].extraCount)
        assertEquals(0, days[2].shifts.size)
        assertEquals(0, days[2].extraCount)
        assertEquals(1, days[3].shifts.size)
        assertEquals(0, days[3].extraCount)
        assertEquals(2, days[4].shifts.size)
        assertEquals(0, days[4].extraCount)
        assertEquals(2, days[5].shifts.size)
        assertEquals(1, days[5].extraCount)
        assertEquals(2, days[6].shifts.size)
        assertEquals(3, days[6].extraCount)
        assertTrue(days[2].isToday)
    }

    @Test
    fun `休息类型显示休，未知类型使用安全兜底`() {
        val today = LocalDate.of(2026, 12, 16)
        val shifts = listOf(
            shift(today, restType, "-", id = 1),
            ShiftEntity(
                id = 2,
                date = today.toString(),
                shiftTypeId = 999,
                startTime = "10:00",
                endTime = "12:00"
            )
        )

        val day = WeeklyScheduleBuilder.build(today, shifts, listOf(restType)).days[2]

        // 上班类型按开始时间排序；休息类型没有时间，稳定排在当天最后。
        assertEquals(listOf("班", "休"), day.shifts.map { it.label })
        assertEquals(restType.color, day.shifts[1].color)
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
}
