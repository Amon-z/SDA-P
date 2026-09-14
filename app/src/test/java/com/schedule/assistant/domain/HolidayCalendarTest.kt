package com.schedule.assistant.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 节假日表的数据校验：这些日期来自国务院办公厅的年度安排，属于硬数据，
 * 用测试固化下来，避免以后批量更新数据时改错。
 */
class HolidayCalendarTest {

    @Test
    fun `国庆节是法定放假`() {
        val info = HolidayCalendar.of("2026-10-01")
        assertEquals("国庆节", info?.name)
        assertTrue(HolidayCalendar.isHoliday("2026-10-01"))
    }

    @Test
    fun `春节假期包含除夕与初一`() {
        assertTrue(HolidayCalendar.isHoliday("2026-02-16")) // 除夕
        assertTrue(HolidayCalendar.isHoliday("2026-02-17")) // 初一
        assertEquals("春节", HolidayCalendar.of("2026-02-15")?.name)
    }

    @Test
    fun `调休上班日不是放假且能被识别`() {
        assertFalse(HolidayCalendar.isHoliday("2026-10-10"))
        assertTrue(HolidayCalendar.isMakeupWorkday("2026-10-10"))
        assertEquals("国庆节后补班", HolidayCalendar.of("2026-10-10")?.name)
    }

    @Test
    fun `普通工作日返回空`() {
        assertNull(HolidayCalendar.of("2026-09-11"))
        assertFalse(HolidayCalendar.isHoliday("2026-09-11"))
        assertFalse(HolidayCalendar.isMakeupWorkday("2026-09-11"))
    }

    @Test
    fun `超出覆盖年份的日期返回空而不是抛异常`() {
        assertNull(HolidayCalendar.of("2027-10-01"))
        assertNull(HolidayCalendar.of(""))
        assertNull(HolidayCalendar.of("不是日期"))
    }

    @Test
    fun `数据覆盖到 2026 年`() {
        assertEquals(2026, HolidayCalendar.lastCoveredYear)
    }
}
