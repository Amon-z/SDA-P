package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 提醒引擎的回归测试 —— 这是 P1「提醒闭环」的核心逻辑：
 * 提醒必须跟着班次走，而不是跟着星期走。
 */
class ReminderPlannerTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val dayShift = ShiftTypeEntity(id = 1, name = "早班", startTime = "08:00", endTime = "18:00")
    private val nightShift = ShiftTypeEntity(id = 2, name = "夜班", startTime = "20:00", endTime = "08:00")
    private val rest = ShiftTypeEntity(id = 3, name = "休息", startTime = "-", endTime = "-")
    private val types = listOf(dayShift, nightShift, rest)

    private fun millis(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), java.time.LocalTime.parse(time), zone)
            .toInstant().toEpochMilli()

    private var nextId = 1L
    private fun shift(date: String, typeId: Long, start: String, end: String) =
        ShiftEntity(id = nextId++, date = date, shiftTypeId = typeId, startTime = start, endTime = end)

    @Test
    fun `早班提前 60 分钟触发`() {
        val now = millis("2026-09-11", "12:00")
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-09-12", 1, "08:00", "18:00")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 60)),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = now,
            zone = zone
        )
        assertEquals(1, plan.size)
        assertEquals("07:00", LocalDate.parse("2026-09-12").let {
            java.time.Instant.ofEpochMilli(plan[0].triggerAtMillis).atZone(zone).toLocalTime().toString().take(5)
        })
        assertEquals("早班", plan[0].shiftTypeName)
    }

    @Test
    fun `休息日没有开始时间因此不产生提醒`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-09-12", 3, "-", "-")),
            types = types,
            rules = mapOf(3L to ReminderRuleEntity(shiftTypeId = 3, leadMinutes = 60)),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = millis("2026-09-11", "12:00"),
            zone = zone
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `未开启规则的班次类型不提醒`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-09-12", 1, "08:00", "18:00")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 60, enabled = false)),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = millis("2026-09-11", "12:00"),
            zone = zone
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `已经过去的提醒不会排入计划`() {
        val plan = ReminderPlanner.plan(
            // 今天的早班，但现在已经过了提醒时间
            shifts = listOf(shift("2026-09-11", 1, "08:00", "18:00")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 60)),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = millis("2026-09-11", "12:00"),
            zone = zone
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `夜班按当天的开始时间提前触发而不是次日`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-09-12", 2, "20:00", "08:00")),
            types = types,
            rules = mapOf(2L to ReminderRuleEntity(shiftTypeId = 2, leadMinutes = 90)),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = millis("2026-09-11", "12:00"),
            zone = zone
        )
        assertEquals(1, plan.size)
        val local = java.time.Instant.ofEpochMilli(plan[0].triggerAtMillis).atZone(zone)
        assertEquals(LocalDate.parse("2026-09-12"), local.toLocalDate())
        assertEquals("18:30", local.toLocalTime().toString().take(5))
    }

    @Test
    fun `多条提醒按时间先后排序`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(
                shift("2026-09-13", 1, "08:00", "18:00"),
                shift("2026-09-12", 2, "20:00", "08:00"),
                shift("2026-09-12", 1, "08:00", "18:00")
            ),
            types = types,
            rules = mapOf(
                1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 60),
                2L to ReminderRuleEntity(shiftTypeId = 2, leadMinutes = 60)
            ),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = millis("2026-09-11", "12:00"),
            zone = zone
        )
        assertEquals(3, plan.size)
        assertEquals("2026-09-12", plan[0].shiftDate)
        assertEquals("早班", plan[0].shiftTypeName)
        assertTrue(plan[0].triggerAtMillis < plan[1].triggerAtMillis)
        assertTrue(plan[1].triggerAtMillis < plan[2].triggerAtMillis)
    }

    @Test
    fun `超出计算窗口的班次不产生提醒`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-10-20", 1, "08:00", "18:00")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 60)),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = millis("2026-09-11", "12:00"),
            zone = zone
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `提前一天可以在前一天触发提醒`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-09-12", 1, "08:00", "18:00")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 1440)),
            from = LocalDate.parse("2026-09-11"),
            days = 2,
            nowMillis = millis("2026-09-10", "12:00"),
            zone = zone
        )
        assertEquals(1, plan.size)
        val local = java.time.Instant.ofEpochMilli(plan[0].triggerAtMillis).atZone(zone)
        assertEquals(LocalDate.parse("2026-09-11"), local.toLocalDate())
        assertEquals("08:00", local.toLocalTime().toString().take(5))
    }

    @Test
    fun `提前一天三小时可以按自定义提前量触发`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-09-12", 1, "08:00", "18:00")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 1620)),
            from = LocalDate.parse("2026-09-11"),
            days = 2,
            nowMillis = millis("2026-09-10", "12:00"),
            zone = zone
        )
        assertEquals(1, plan.size)
        val local = java.time.Instant.ofEpochMilli(plan[0].triggerAtMillis).atZone(zone)
        assertEquals(LocalDate.parse("2026-09-11"), local.toLocalDate())
        assertEquals("05:00", local.toLocalTime().toString().take(5))
    }

    @Test
    fun `跨月提醒按实际触发时间排入计划`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-10-01", 1, "00:30", "08:30")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 60)),
            from = LocalDate.parse("2026-09-30"),
            days = 2,
            nowMillis = millis("2026-09-29", "12:00"),
            zone = zone
        )
        assertEquals(1, plan.size)
        val local = java.time.Instant.ofEpochMilli(plan[0].triggerAtMillis).atZone(zone)
        assertEquals(LocalDate.parse("2026-09-30"), local.toLocalDate())
        assertEquals("23:30", local.toLocalTime().toString().take(5))
    }

    @Test
    fun `班次日期在窗口外但提前触发时刻在窗口内时仍会提醒`() {
        // 窗口是 [9/11, 9/18)，这条班次在 9/18；提前一天后实际触发于 9/17，仍在窗口内。
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-09-18", 1, "12:00", "18:00")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 1440)),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = millis("2026-09-11", "00:00"),
            zone = zone
        )
        assertEquals(1, plan.size)
        val local = java.time.Instant.ofEpochMilli(plan[0].triggerAtMillis).atZone(zone)
        assertEquals(LocalDate.parse("2026-09-17"), local.toLocalDate())
        assertEquals("12:00", local.toLocalTime().toString().take(5))
    }

    @Test
    fun `触发时刻落在窗口之外的班次会被过滤`() {
        val plan = ReminderPlanner.plan(
            shifts = listOf(shift("2026-09-18", 1, "12:00", "18:00")),
            types = types,
            rules = mapOf(1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 30)),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = millis("2026-09-11", "00:00"),
            zone = zone
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `requestCode 对同一条提醒稳定、不同排班不冲突`() {
        val a = com.schedule.assistant.service.ReminderScheduler.requestCodeOf(101L)
        val b = com.schedule.assistant.service.ReminderScheduler.requestCodeOf(101L)
        val c = com.schedule.assistant.service.ReminderScheduler.requestCodeOf(102L)
        assertEquals(a, b)
        assertTrue(a != c)
        assertTrue(a >= 0)
    }

    @Test
    fun `同一天多条排班会各自产生提醒且 requestCode 不冲突`() {
        val now = millis("2026-09-11", "12:00")
        val plan = ReminderPlanner.plan(
            shifts = listOf(
                shift("2026-09-12", 1, "08:00", "18:00"),   // 早班
                shift("2026-09-12", 2, "20:00", "08:00")    // 同一天的夜班
            ),
            types = types,
            rules = mapOf(
                1L to ReminderRuleEntity(shiftTypeId = 1, leadMinutes = 60),
                2L to ReminderRuleEntity(shiftTypeId = 2, leadMinutes = 60)
            ),
            from = LocalDate.parse("2026-09-11"),
            days = 7,
            nowMillis = now,
            zone = zone
        )
        assertEquals(2, plan.size)
        val codes = plan.map { com.schedule.assistant.service.ReminderScheduler.requestCodeOf(it) }
        assertEquals(2, codes.toSet().size) // 两条提醒的 requestCode 必须不同，否则会互相覆盖
    }
}
