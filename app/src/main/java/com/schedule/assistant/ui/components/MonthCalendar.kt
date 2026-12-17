package com.schedule.assistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schedule.assistant.core.WEEKDAY_LABELS
import com.schedule.assistant.domain.HolidayInfo
import com.schedule.assistant.ui.theme.isAppInDarkTheme
import java.time.LocalDate
import java.time.YearMonth

/** 日历单元格需要展示的信息 */
data class DayEntry(val label: String, val color: Color)

data class DayCell(
    val date: LocalDate,
    val inMonth: Boolean,
    /** 当天的排班（P2 起可能多条） */
    val entries: List<DayEntry> = emptyList(),
    /** 法定节假日或调休上班日（无则为 null） */
    val holiday: HolidayInfo? = null
) {
    val firstColor: Color? get() = entries.firstOrNull()?.color
    val label: String? get() = entries.firstOrNull()?.label
}

/**
 * 自绘月历（周一起始）。不使用第三方日历库，避免依赖升级带来的 API 风险。
 */
@Composable
fun MonthCalendar(
    month: YearMonth,
    cells: List<DayCell>,
    selectedDate: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    batchSelectedDates: Set<LocalDate> = emptySet(),
    selectionMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }

    Column(modifier = modifier) {
        // 星期表头
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            WEEKDAY_LABELS.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 6 行 × 7 列
        cells.chunked(7).forEach { week ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                week.forEach { cell ->
                    DayBox(
                        cell = cell,
                        isToday = cell.date == today,
                        isSelected = !selectionMode && cell.date == selectedDate,
                        isBatchSelected = cell.date in batchSelectedDates,
                        selectionMode = selectionMode,
                        onClick = { onSelect(cell.date) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DayBox(
    cell: DayCell,
    isToday: Boolean,
    isSelected: Boolean,
    isBatchSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val baseColor = cell.firstColor
    val isOffDay = cell.holiday?.isOffDay == true
    val shiftBackgroundAlpha = if (isAppInDarkTheme()) 0.34f else 0.14f
    val bg = when {
        isBatchSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        baseColor != null -> baseColor.copy(alpha = shiftBackgroundAlpha)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = when {
        isBatchSelected -> MaterialTheme.colorScheme.primary
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        else -> Color.Transparent
    }
    val textColor = when {
        !cell.inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        // 节假日按中式日历习惯显示为红色
        isOffDay -> Color(0xFFE53935)
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(bg)
            .border(if (isBatchSelected) 2.dp else 1.5.dp, borderColor, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                color = textColor
            )
            // 一天一条：显示班次名称
            if (cell.entries.size == 1) {
                Text(
                    text = cell.entries.first().label,
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = textColor,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
            // 一天多条：用彩色小条表示，最多显示 3 条
            if (cell.entries.size > 1) {
                Row(
                    Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    cell.entries.take(3).forEach { entry ->
                        Box(
                            Modifier
                                .width(10.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(entry.color)
                        )
                    }
                    if (cell.entries.size > 3) {
                        Text(
                            "+${cell.entries.size - 3}",
                            fontSize = 7.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (selectionMode && isBatchSelected) {
            Text(
                text = "✓",
                fontSize = 9.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 2.dp, start = 3.dp)
            )
        }
        // 右上角标记：休 = 法定节假日，班 = 调休上班日
        if (cell.holiday != null) {
            Text(
                text = if (isOffDay) "休" else "班",
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (isOffDay) Color(0xFFE53935) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 3.dp)
            )
        }
    }
}
