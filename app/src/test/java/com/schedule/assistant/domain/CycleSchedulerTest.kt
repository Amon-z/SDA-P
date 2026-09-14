package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 周期排班：周期推进 + 休息日（周末/法定节假日/调休）+ 权重比较。
 *
 * 用的都是固定日期，不依赖"今天"：
 *  2026-09-14 周一，09-19 周六，09-20 周日但属调休上班日（中秋节前补班），
 *  09-25 ~ 09-27 中秋节（法定放假），10-01 国庆节（法定放假）。
 */
class CycleSchedulerTest {

    private val anchor = LocalDate.of(2026, 9, 14)   // 周一

    private fun type(id: Long, name: String, start: String, end: String, weight: Int = 2) =
        ShiftTypeEntity(
            id = id, name = name, startTime = start, endTime = end,
            weight = weight, updatedAt = 0L
        )

    private val morning = type(1, "早班", "08:00", "18:00")
    private val night = type(2, "夜班", "20:00", "08:00")
    private val restType = type(3, "休息", "-", "-")
    private val types = listOf(morning, night, restType)

    // ---------- 周期推进 ----------

    @Test
    fun `周期下标按锚点循环，锚点之前也能算`() {
        assertEquals(0, CycleScheduler.indexInCycle(anchor, anchor, 6))
        assertEquals(2, CycleScheduler.indexInCycle(anchor.plusDays(2), anchor, 6))
        assertEquals(0, CycleScheduler.indexInCycle(anchor.plusDays(6), anchor, 6))
        assertEquals(5, CycleScheduler.indexInCycle(anchor.minusDays(1), anchor, 6))
    }

    @Test
    fun `天数计算与上限`() {
        assertEquals(7, CycleScheduler.dayCount(anchor, anchor.plusDays(6)))
        assertEquals(1, CycleScheduler.dayCount(anchor, anchor))
        assertEquals(0, CycleScheduler.dayCount(anchor, anchor.minusDays(1)))
    }

    // ---------- 休息日 ----------

    @Test
    fun `周六周日算休息日`() {
        assertTrue(CycleScheduler.isRestDay(LocalDate.of(2026, 9, 19)))   // 周六
        assertTrue(CycleScheduler.isRestDay(LocalDate.of(2026, 9, 27)))   // 周日（中秋假期内）
        assertEquals(false, CycleScheduler.isRestDay(anchor))             // 周一
    }

    @Test
    fun `调休上班日不算休息日`() {
        val makeUp = LocalDate.of(2026, 9, 20)                            // 周日，但调休上班
        assertEquals(false, CycleScheduler.isRestDay(makeUp))
    }

    @Test
    fun `法定节假日算休息日`() {
        assertTrue(CycleScheduler.isRestDay(LocalDate.of(2026, 10, 1)))   // 国庆节
        assertEquals("法定节假日（国庆节）", CycleScheduler.restReason(LocalDate.of(2026, 10, 1)))
    }

    // ---------- 权重 ----------

    @Test
    fun `班次权重大于休息日权重时周末照常上班`() {
        val saturday = LocalDate.of(2026, 9, 19)
        val plan = CycleScheduler.resolve(saturday, anchor, listOf(morning.id), types, true, 1)
        assertTrue(plan is DayPlan.Work)
        assertEquals(morning.id, (plan as DayPlan.Work).typeId)
        assertTrue(plan.reason.contains("权重"))
    }

    @Test
    fun `班次权重不高于休息日权重时让位休息`() {
        val light = morning.copy(weight = 1)
        val saturday = LocalDate.of(2026, 9, 19)
        val plan = CycleScheduler.resolve(saturday, anchor, listOf(light.id), listOf(light), true, 1)
        assertTrue(plan is DayPlan.Rest)
    }

    @Test
    fun `权重相等按休息算`() {
        val equal = morning.copy(weight = 1)
        val saturday = LocalDate.of(2026, 9, 19)
        assertTrue(CycleScheduler.resolve(saturday, anchor, listOf(equal.id), listOf(equal), true, 1) is DayPlan.Rest)
        // 休息日权重调低到 0 后，同样的班次就能盖过它
        assertTrue(CycleScheduler.resolve(saturday, anchor, listOf(equal.id), listOf(equal), true, 0) is DayPlan.Work)
    }

    @Test
    fun `关掉休息日后周末也按周期排班`() {
        val saturday = LocalDate.of(2026, 9, 19)
        assertEquals(false, CycleScheduler.isRestDay(saturday, restOn = false))
        assertTrue(CycleScheduler.resolve(saturday, anchor, listOf(morning.id), types, false, 1) is DayPlan.Work)
    }

    @Test
    fun `周期里排休息的日子不排班`() {
        val plan = CycleScheduler.resolve(anchor, anchor, listOf<Long?>(null), types, true, 1)
        assertTrue(plan is DayPlan.Rest)
    }

    @Test
    fun `不计工时的类型按休息处理`() {
        val plan = CycleScheduler.resolve(anchor, anchor, listOf(restType.id), types, true, 1)
        assertTrue(plan is DayPlan.Rest)
        assertEquals(false, CycleScheduler.isWorkType(restType))
        assertTrue(CycleScheduler.isWorkType(night))
    }

    // ---------- 生成 ----------

    @Test
    fun `生成统计上班与休息天数，并数出休息日上班的天数`() {
        // 9/14 周一 ~ 9/20 周日；其中 9/19 周六是休息日，9/20 是调休上班日
        val start = LocalDate.of(2026, 9, 14)
        val end = LocalDate.of(2026, 9, 20)
        val plan = CycleScheduler.generate(start, end, anchor, listOf(morning.id), types, true, 1)

        assertEquals(7, plan.days)
        assertEquals(7, plan.workDays)          // 权重 2 > 1，周六也照排
        assertEquals(0, plan.restDays)
        assertEquals(1, plan.workedOnRestDays)  // 周六
        assertEquals(7, plan.shifts.size)
        assertEquals("08:00", plan.shifts.first().startTime)
    }

    @Test
    fun `权重要求更高时周末会休息`() {
        val start = LocalDate.of(2026, 9, 14)
        val end = LocalDate.of(2026, 9, 20)
        val plan = CycleScheduler.generate(start, end, anchor, listOf(morning.id), types, true, 3)

        assertEquals(6, plan.workDays)          // 周六让位
        assertEquals(1, plan.restDays)
        assertEquals(0, plan.workedOnRestDays)
    }

    @Test
    fun `周期中有休息日时按周期休息`() {
        // 4 天一轮：早、早、夜、休  → 7 天里第 4、8 天休（第 8 天不在区间内）
        val seq = listOf<Long?>(morning.id, morning.id, night.id, null)
        val plan = CycleScheduler.generate(
            LocalDate.of(2026, 9, 14), LocalDate.of(2026, 9, 20), anchor, seq, types, true, 1
        )
        assertEquals(7, plan.days)
        assertEquals(6, plan.workDays)   // 9/17 是周期第 4 天 → 休息；周六照排
        assertEquals(1, plan.restDays)
    }

    @Test
    fun `24小时班的时间原样写入`() {
        val plan = CycleScheduler.generate(
            LocalDate.of(2026, 9, 14), LocalDate.of(2026, 9, 14), anchor, listOf(night.id), types, true, 1
        )
        assertEquals(1, plan.shifts.size)
        assertEquals("20:00", plan.shifts.single().startTime)
        assertEquals("08:00", plan.shifts.single().endTime)
    }

    @Test
    fun `超上限或反向区间返回空`() {
        val tooLong = CycleScheduler.generate(
            anchor, anchor.plusDays(CycleScheduler.MAX_DAYS.toLong()), anchor,
            listOf(morning.id), types, true, 1
        )
        assertTrue(tooLong.shifts.isEmpty())
        assertEquals(CycleScheduler.MAX_DAYS + 1, tooLong.days)

        val reversed = CycleScheduler.generate(
            anchor, anchor.minusDays(1), anchor, listOf(morning.id), types, true, 1
        )
        assertTrue(reversed.shifts.isEmpty())

        val empty = CycleScheduler.generate(anchor, anchor, anchor, emptyList(), types, true, 1)
        assertTrue(empty.shifts.isEmpty())
    }

    // ---------- 预设 ----------

    @Test
    fun `预设能映射成班次类型 id`() {
        val preset = CycleScheduler.PRESETS.first { it.name == "做二休二" }
        val ids = CycleScheduler.mapPresetToIds(preset, types)
        assertEquals(listOf(morning.id, morning.id, null, null), ids)
        assertEquals("早班 / 早班 / 休 / 休", CycleScheduler.describe(ids, types))
    }
}
