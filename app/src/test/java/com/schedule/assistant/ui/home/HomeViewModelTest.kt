package com.schedule.assistant.ui.home

import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): HomeViewModel {
        val shiftRepository = mockk<ShiftRepository>()
        every { shiftRepository.observeBetween(any(), any()) } returns flowOf(emptyList())
        every { shiftRepository.observeAll() } returns flowOf(emptyList())

        val shiftTypeRepository = mockk<ShiftTypeRepository>()
        every { shiftTypeRepository.observeAll() } returns flowOf(emptyList())
        return HomeViewModel(shiftRepository, shiftTypeRepository)
    }

    @Test
    fun `月视图切换周期时保持选中日期不变`() {
        val viewModel = createViewModel()
        val selected = LocalDate.of(2026, 1, 17)

        viewModel.selectDate(selected)
        viewModel.navigatePeriod(1)

        assertEquals(LocalDate.of(2026, 2, 17), viewModel.viewDate.value)
        assertEquals(selected, viewModel.selectedDate.value)

        // 模拟继续横滑到 3 月：视图周期继续前进，选中日期保持不变。
        viewModel.onPagerSettled(
            CalendarViewMode.MONTH,
            CalendarPager.pageFor(CalendarViewMode.MONTH, LocalDate.of(2026, 3, 1))
        )
        assertEquals(LocalDate.of(2026, 3, 17), viewModel.viewDate.value)
        assertEquals(selected, viewModel.selectedDate.value)
    }

    @Test
    fun `周视图切换周期时保持选中日期不变`() {
        val viewModel = createViewModel()
        val selected = LocalDate.of(2026, 1, 17) // 周六

        viewModel.selectDate(selected)
        viewModel.setViewMode(CalendarViewMode.WEEK)
        viewModel.navigatePeriod(1)

        assertEquals(LocalDate.of(2026, 1, 24), viewModel.viewDate.value)
        assertEquals(selected, viewModel.selectedDate.value)

        viewModel.onPagerSettled(
            CalendarViewMode.WEEK,
            CalendarPager.pageFor(CalendarViewMode.WEEK, LocalDate.of(2026, 1, 26))
        )
        assertEquals(LocalDate.of(2026, 1, 31), viewModel.viewDate.value)
        assertEquals(selected, viewModel.selectedDate.value)
    }

    @Test
    fun `手动点选日期才同时更新选中日期与视图周期`() {
        val viewModel = createViewModel()
        val picked = LocalDate.of(2026, 3, 8)

        viewModel.selectDate(picked)

        assertEquals(picked, viewModel.selectedDate.value)
        assertEquals(picked, viewModel.viewDate.value)
    }

    @Test
    fun `日视图切换日期时同步更新选中日期`() {
        val viewModel = createViewModel()
        val selected = LocalDate.of(2026, 1, 17)

        viewModel.selectDate(selected)
        viewModel.setViewMode(CalendarViewMode.DAY)
        viewModel.navigatePeriod(1)

        assertEquals(LocalDate.of(2026, 1, 18), viewModel.viewDate.value)
        assertEquals(LocalDate.of(2026, 1, 18), viewModel.selectedDate.value)
    }

    @Test
    fun `全选当前周期使用正在浏览的月份而不是选中日期所在月份`() {
        val viewModel = createViewModel()

        viewModel.selectDate(LocalDate.of(2026, 1, 17))
        viewModel.setBatchMode(true)
        viewModel.navigatePeriod(1)
        viewModel.selectAllCurrentPeriod()

        assertEquals(28, viewModel.selectedBatchDates.value.size)
        assertEquals("2026-02-01", viewModel.selectedBatchDates.value.min())
        assertEquals("2026-02-28", viewModel.selectedBatchDates.value.max())
    }
}
