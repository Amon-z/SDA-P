package com.schedule.assistant.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalendarModelsTest {

    @Test
    fun `月周日的周期边界与锚点正确`() {
        val anchor = LocalDate.of(2026, 9, 16)

        val month = CalendarPeriods.of(CalendarViewMode.MONTH, anchor)
        assertEquals(LocalDate.of(2026, 9, 1), month.startDate)
        assertEquals(LocalDate.of(2026, 9, 30), month.endDate)

        // 2026-09-13 是周日，仍应归入从周一 9 月 7 日开始的这一周。
        val week = CalendarPeriods.of(CalendarViewMode.WEEK, LocalDate.of(2026, 9, 13))
        assertEquals(LocalDate.of(2026, 9, 7), week.startDate)
        assertEquals(LocalDate.of(2026, 9, 13), week.endDate)

        val day = CalendarPeriods.of(CalendarViewMode.DAY, anchor)
        assertEquals(anchor, day.startDate)
        assertEquals(anchor, day.endDate)
    }

    @Test
    fun `切换周期按当前粒度增减`() {
        val date = LocalDate.of(2026, 1, 31)

        assertEquals(
            LocalDate.of(2026, 2, 28),
            CalendarPeriods.navigated(CalendarViewMode.MONTH, date, 1)
        )
        assertEquals(
            LocalDate.of(2026, 2, 7),
            CalendarPeriods.navigated(CalendarViewMode.WEEK, date, 1)
        )
        assertEquals(
            LocalDate.of(2026, 2, 1),
            CalendarPeriods.navigated(CalendarViewMode.DAY, date, 1)
        )
    }

    @Test
    fun `标题会随视图显示月周日的范围`() {
        assertEquals("2026 年 9 月", CalendarPeriods.title(CalendarViewMode.MONTH, LocalDate.of(2026, 9, 16)))
        assertEquals(
            "2026 年 9 月 7 日 - 13 日",
            CalendarPeriods.title(CalendarViewMode.WEEK, LocalDate.of(2026, 9, 9))
        )
        assertEquals(
            "2026 年 9 月 28 日 - 10 月 4 日",
            CalendarPeriods.title(CalendarViewMode.WEEK, LocalDate.of(2026, 9, 30))
        )
        assertEquals(
            "2026 年 12 月 28 日 - 2027 年 1 月 3 日",
            CalendarPeriods.title(CalendarViewMode.WEEK, LocalDate.of(2026, 12, 30))
        )
        assertEquals(
            "2026 年 9 月 9 日 · 周三",
            CalendarPeriods.title(CalendarViewMode.DAY, LocalDate.of(2026, 9, 9))
        )
    }

    @Test
    fun `周期日期列表包含边界内的每一天`() {
        assertEquals(
            30,
            CalendarPeriods.dates(CalendarPeriods.of(CalendarViewMode.MONTH, LocalDate.of(2026, 9, 1))).size
        )
        assertEquals(
            7,
            CalendarPeriods.dates(CalendarPeriods.of(CalendarViewMode.WEEK, LocalDate.of(2026, 9, 1))).size
        )
        assertEquals(
            listOf(LocalDate.of(2026, 9, 1)),
            CalendarPeriods.dates(CalendarPeriods.of(CalendarViewMode.DAY, LocalDate.of(2026, 9, 1)))
        )
    }

    @Test
    fun `月视图扩展范围覆盖相邻月的完整 42 格`() {
        // 2026-09 的网格从 8/31 开始；8 月网格从 7/27 开始，10 月网格到 11/8 结束。
        assertEquals(
            LocalDate.of(2026, 7, 27) to LocalDate.of(2026, 11, 8),
            CalendarPeriods.expandedRange(CalendarViewMode.MONTH, LocalDate.of(2026, 9, 16))
        )
        assertEquals(
            LocalDate.of(2026, 8, 31) to LocalDate.of(2026, 9, 20),
            CalendarPeriods.expandedRange(CalendarViewMode.WEEK, LocalDate.of(2026, 9, 9))
        )
        assertEquals(
            LocalDate.of(2026, 9, 8) to LocalDate.of(2026, 9, 10),
            CalendarPeriods.expandedRange(CalendarViewMode.DAY, LocalDate.of(2026, 9, 9))
        )
    }

    @Test
    fun `Pager 页号与日期可以稳定往返`() {
        val dates = listOf(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 2, 28),
            LocalDate.of(2026, 9, 16),
            LocalDate.of(2030, 12, 31)
        )
        CalendarViewMode.entries.forEach { mode ->
            dates.forEach { date ->
                val page = CalendarPager.pageFor(mode, date)
                assertTrue(page in 0 until CalendarPager.pageCount(mode))
                assertEquals(date, CalendarPager.dateForPage(mode, page, date))
            }
        }
    }

    @Test
    fun `月视图翻页保留日号并在月末自动收敛`() {
        val anchor = LocalDate.of(2026, 1, 31)
        val februaryPage = CalendarPager.pageFor(CalendarViewMode.MONTH, LocalDate.of(2026, 2, 1))
        assertEquals(
            LocalDate.of(2026, 2, 28),
            CalendarPager.dateForPage(CalendarViewMode.MONTH, februaryPage, anchor)
        )
    }

    @Test
    fun `周视图滑动会整体平移七天`() {
        val anchor = LocalDate.of(2026, 12, 28) // 周一
        val nextPage = CalendarPager.pageFor(CalendarViewMode.WEEK, LocalDate.of(2027, 1, 4))
        assertEquals(
            LocalDate.of(2027, 1, 4),
            CalendarPager.dateForPage(CalendarViewMode.WEEK, nextPage, anchor)
        )
    }
}
