package com.schedule.assistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.schedule.assistant.core.toKey
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.HolidayCalendar
import com.schedule.assistant.ui.components.BarChart
import com.schedule.assistant.ui.components.DayCell
import com.schedule.assistant.ui.components.DayEntry
import com.schedule.assistant.ui.components.DonutChart
import com.schedule.assistant.ui.components.MonthCalendar
import com.schedule.assistant.ui.home.MonthOverview
import com.schedule.assistant.ui.reminder.LeadTimeSelector
import com.schedule.assistant.ui.theme.ScheduleTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/**
 * 界面冒烟测试：在 JVM 上用 Robolectric 真实渲染 Compose 组件。
 * 目的不是覆盖交互细节，而是确保"打开页面不会崩"——尤其是自绘图表在空数据下的边界情况。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun cellsFor(month: YearMonth): List<DayCell> {
        val first = month.atDay(1)
        val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
        return (0 until 42).map { i ->
            val date = start.plusDays(i.toLong())
            DayCell(
                date = date,
                inMonth = YearMonth.from(date) == month,
                entries = if (date.dayOfMonth % 5 == 0) {
                    // 每 5 天给两条排班，顺带覆盖"一天多条"的渲染分支
                    listOf(
                        DayEntry("早班", Color(0xFF4CAF50)),
                        DayEntry("夜班", Color(0xFF2196F3))
                    )
                } else emptyList(),
                holiday = HolidayCalendar.of(date.toString())
            )
        }
    }

    @Test
    fun `月历能正常渲染并显示数字`() {
        val month = YearMonth.of(2026, 9)
        composeRule.setContent {
            ScheduleTheme {
                MonthCalendar(
                    month = month,
                    cells = cellsFor(month),
                    selectedDate = LocalDate.of(2026, 9, 11),
                    onSelect = {},
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        // 相邻月份的同一天数字会重复出现（如 9/11 与 10/11），因此用集合断言
        composeRule.onAllNodesWithText("11").assertCountEquals(2)
        composeRule.onNodeWithText("一").assertExists()
    }

    @Test
    fun `所有班次汇总在空间不足时自动换行`() {
        val types = (1..12).map { index ->
            ShiftTypeEntity(
                id = index.toLong(),
                name = "类型$index",
                color = 0xFF2196F3.toInt()
            )
        }
        val shifts = types.map { type ->
            ShiftEntity(
                id = type.id,
                date = "2026-12-16",
                shiftTypeId = type.id
            )
        }

        composeRule.setContent {
            ScheduleTheme {
                Box(Modifier.width(220.dp)) {
                    MonthOverview(
                        shiftMap = mapOf("2026-12-16" to shifts),
                        types = types
                    )
                }
            }
        }

        types.forEach { type ->
            composeRule.onNodeWithText("${type.name} 1").assertExists()
        }
        val first = composeRule.onNodeWithText("类型1 1").getUnclippedBoundsInRoot()
        val last = composeRule.onNodeWithText("类型12 1").getUnclippedBoundsInRoot()
        assertTrue("班次汇总应自动换行，而不是挤在同一行", last.top > first.top)
    }

    @Test
    fun `环形图在有数据与空数据下都不崩`() {
        composeRule.setContent {
            ScheduleTheme {
                DonutChart(
                    slices = listOf(Color.Green to 3f, Color.Blue to 2f),
                    centerTop = "5",
                    centerBottom = "天"
                )
            }
        }
        composeRule.onNodeWithText("5").assertExists()
    }

    @Test
    fun `环形图空数据不崩溃`() {
        composeRule.setContent {
            ScheduleTheme {
                DonutChart(slices = emptyList(), centerTop = "0", centerBottom = "天")
            }
        }
        composeRule.onNodeWithText("0").assertExists()
    }

    @Test
    fun `柱状图在零值下不崩`() {
        composeRule.setContent {
            ScheduleTheme {
                BarChart(
                    bars = listOf(
                        Triple("2026-09-01", 0f, Color.Blue),
                        Triple("2026-09-02", 10f, Color.Blue)
                    ),
                    maxValue = 0f
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `柱状图在空列表下不崩`() {
        composeRule.setContent {
            ScheduleTheme { BarChart(bars = emptyList(), maxValue = 1f) }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `深色主题下组件同样可渲染`() {
        composeRule.setContent {
            ScheduleTheme(themeMode = 2) {
                DonutChart(
                    slices = listOf(Color.Red to 1f),
                    centerTop = "1",
                    centerBottom = "天"
                )
            }
        }
        composeRule.onNodeWithText("1").assertExists()
    }

    @Test
    fun `Android 12 动态取色主题可正常渲染`() {
        composeRule.setContent {
            ScheduleTheme(themeMode = 1, dynamicColor = true) {
                Text("动态主题")
            }
        }
        composeRule.onNodeWithText("动态主题").assertExists()
    }

    @Test
    fun `提醒提前量当前预设项具有选中状态`() {
        composeRule.setContent {
            ScheduleTheme {
                Box(Modifier.width(340.dp)) {
                    LeadTimeSelector(
                        leadMinutes = 10,
                        onSelect = {},
                        onCustomClick = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("10 分钟").assertIsSelected()
        composeRule.onNodeWithText("15 分钟").assertIsNotSelected()
        composeRule.onNodeWithText("自定义").assertIsNotSelected()
    }

    @Test
    fun `自定义提前量格式化显示并保持选中`() {
        composeRule.setContent {
            ScheduleTheme {
                Box(Modifier.width(340.dp)) {
                    LeadTimeSelector(
                        leadMinutes = 1500,
                        onSelect = {},
                        onCustomClick = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("自定义 · 1 天 1 小时").assertIsSelected()
        composeRule.onNodeWithText("1 天").assertIsNotSelected()
    }
}
