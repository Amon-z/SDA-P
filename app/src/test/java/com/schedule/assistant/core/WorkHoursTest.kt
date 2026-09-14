package com.schedule.assistant.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 工时口径的回归测试。
 * 这些规则是从旧版本迁移过来的，迁移不允许改变行为，因此必须有测试守住。
 */
class WorkHoursTest {

    @Test
    fun `普通班次按时间差计算`() {
        assertEquals(10.0, WorkHours.of("08:00", "18:00"), 0.001)
    }

    @Test
    fun `跨天夜班自动加 24 小时`() {
        assertEquals(12.0, WorkHours.of("20:00", "08:00"), 0.001)
    }

    @Test
    fun `起止时间相同视为 24 小时工作制`() {
        assertEquals(24.0, WorkHours.of("00:00", "00:00"), 0.001)
        assertEquals(24.0, WorkHours.of("08:00", "08:00"), 0.001)
    }

    @Test
    fun `结束时间为 00-00 按 23-59 计算`() {
        assertEquals(15.983, WorkHours.of("08:00", "00:00"), 0.01)
    }

    @Test
    fun `休息日与空值不计工时`() {
        assertEquals(0.0, WorkHours.of("-", "-"), 0.001)
        assertEquals(0.0, WorkHours.of("", ""), 0.001)
        assertEquals(0.0, WorkHours.of(null, "18:00"), 0.001)
    }

    @Test
    fun `非法时间格式不计工时`() {
        assertEquals(0.0, WorkHours.of("25:00", "18:00"), 0.001)
        assertEquals(0.0, WorkHours.of("8:00", "18:00"), 0.001)
    }
}
