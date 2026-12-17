package com.schedule.assistant.widget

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
    fun `无论今天是周几，一周都固定从周一排到周日`() {
        val monday = LocalDate.of(2026, 12, 14)
        val wednesday = LocalDate.of(2026, 12, 16)
        val sunday = LocalDate.of(2026, 12, 20)

        listOf(monday, wednesday, sunday).forEach { today ->
            val model = WeeklyScheduleBuilder.build(today, emptyList(), emptyList())
            assertEquals(monday, model.weekStart)
            assertEquals(sunday, model.weekEnd)
            assertEquals(
                listOf("一", "二", "三", "四", "五", "六", "日"),
                model.days.map { it.weekdayLabel }
            )
            assertEquals(
                (0L..6L).map { monday.plusDays(it) },
                model.days.map { it.date }
            )
        }
    }

    @Test
    fun `跨月和跨年的一周范围文案正确`() {
        val crossYear = WeeklyScheduleBuilder.build(
            LocalDate.of(2026, 12, 31),
            emptyList(),
            emptyList()
        )
        assertEquals("2026年12月28日 - 2027年1月3日", crossYear.rangeLabel)
        assertEquals(LocalDate.of(2026, 12, 28), crossYear.weekStart)
        assertEquals(LocalDate.of(2027, 1, 3), crossYear.weekEnd)

        val crossMonth = WeeklyScheduleBuilder.build(
            LocalDate.of(2026, 1, 29),
            emptyList(),
            emptyList()
        )
        assertEquals("1月26日 - 2月1日", crossMonth.rangeLabel)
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
        val day = model.days.first()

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

        val day = WeeklyScheduleBuilder.build(monday, shifts, listOf(customType)).days.first()

        assertEquals("门诊早班", day.shifts.single().label)
    }

    @Test
    fun `零条、一条、两条和更多班次的计数正确`() {
        val monday = LocalDate.of(2026, 12, 14)
        val shifts = buildList {
            // 周二 1 条，周三 2 条，周四 3 条，周五 5 条；周一保持为空。
            for (i in 0 until 1) add(shift(monday.plusDays(1), workType, "08:00", i.toLong()))
            for (i in 0 until 2) add(shift(monday.plusDays(2), workType, "08:00", (10 + i).toLong()))
            for (i in 0 until 3) add(shift(monday.plusDays(3), workType, "08:00", (20 + i).toLong()))
            for (i in 0 until 5) add(shift(monday.plusDays(4), workType, "08:00", (30 + i).toLong()))
        }

        val days = WeeklyScheduleBuilder.build(monday, shifts, listOf(workType)).days
        assertEquals(0, days[0].shifts.size)
        assertEquals(0, days[0].extraCount)
        assertEquals(1, days[1].shifts.size)
        assertEquals(0, days[1].extraCount)
        assertEquals(2, days[2].shifts.size)
        assertEquals(0, days[2].extraCount)
        assertEquals(2, days[3].shifts.size)
        assertEquals(1, days[3].extraCount)
        assertEquals(2, days[4].shifts.size)
        assertEquals(3, days[4].extraCount)
        assertTrue(days[0].isToday)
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
