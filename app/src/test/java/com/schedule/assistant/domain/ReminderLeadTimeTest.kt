package com.schedule.assistant.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderLeadTimeTest {

    @Test
    fun `提前量格式化为天小时分钟`() {
        assertEquals("不提前", ReminderLeadTime.format(0))
        assertEquals("10 分钟", ReminderLeadTime.format(10))
        assertEquals("1 小时", ReminderLeadTime.format(60))
        assertEquals("1 小时 30 分钟", ReminderLeadTime.format(90))
        assertEquals("1 天", ReminderLeadTime.format(1440))
        assertEquals("1 天 3 小时", ReminderLeadTime.format(1620))
        assertEquals("7 天", ReminderLeadTime.format(10080))
    }

    @Test
    fun `提前量范围为一分钟到七天`() {
        assertTrue(ReminderLeadTime.isValid(1))
        assertTrue(ReminderLeadTime.isValid(10080))
        assertFalse(ReminderLeadTime.isValid(0))
        assertFalse(ReminderLeadTime.isValid(10081))
        assertEquals(1, ReminderLeadTime.clamp(0))
        assertEquals(10080, ReminderLeadTime.clamp(20000))
    }

    @Test
    fun `自定义天小时分钟换算与校验正确`() {
        assertEquals(1620, ReminderLeadTime.totalMinutes(1, 3, 0))
        assertEquals(10080, ReminderLeadTime.totalMinutes(7, 0, 0))
        assertEquals(61, ReminderLeadTime.totalMinutes(0, 1, 1))
        assertNull(ReminderLeadTime.totalMinutes(0, 0, 0))
        assertNull(ReminderLeadTime.totalMinutes(7, 0, 1))
        assertNull(ReminderLeadTime.totalMinutes(-1, 0, 0))
    }
}
