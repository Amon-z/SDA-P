package com.schedule.assistant.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schedule.assistant.core.WEEKDAY_LABELS
import com.schedule.assistant.core.toKey
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.CycleScheduler
import com.schedule.assistant.domain.HolidayCalendar
import com.schedule.assistant.ui.components.DayCell
import com.schedule.assistant.ui.components.DayEntry
import com.schedule.assistant.ui.components.MonthCalendar
import com.schedule.assistant.ui.theme.isAppInDarkTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * 月 / 周 / 日三套日历视图的 Pager 容器。
 *
 * 每一页都对应一个完整周期，左右滑动会平滑切到相邻周期；顶部箭头与 Pager 共用
 * 当前视图周期，而选中日期独立保存，因此月/周视图翻页不会改变下方选中的日期。
 */
@Composable
internal fun CalendarPagerSection(
    viewMode: CalendarViewMode,
    viewDate: LocalDate,
    selectedDate: LocalDate,
    shiftMap: Map<String, List<ShiftEntity>>,
    types: List<ShiftTypeEntity>,
    batchMode: Boolean,
    selectedBatchDates: Set<String>,
    onDateClick: (LocalDate) -> Unit,
    onPagerSettled: (CalendarViewMode, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val typeById = remember(types) { types.associateBy { it.id } }
    val batchSelectedLocalDates = remember(selectedBatchDates) {
        selectedBatchDates.mapNotNull { key ->
            runCatching { LocalDate.parse(key) }.getOrNull()
        }.toSet()
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val pageHeight = when (viewMode) {
            CalendarViewMode.MONTH -> ((maxWidth - 44.dp) / 7f) * 6f + 72.dp
            CalendarViewMode.WEEK -> 358.dp
            CalendarViewMode.DAY -> 252.dp
        }

        key(viewMode) {
            val pagerState = rememberPagerState(
                initialPage = CalendarPager.pageFor(viewMode, viewDate),
                pageCount = { CalendarPager.pageCount(viewMode) }
            )

            // 顶部箭头、今天按钮或手动点击日期改变视图周期时，立即同步到对应页。
            LaunchedEffect(viewMode, viewDate) {
                val targetPage = CalendarPager.pageFor(viewMode, viewDate)
                if (pagerState.currentPage != targetPage) {
                    pagerState.scrollToPage(targetPage)
                }
            }

            // 用户左右滑动停稳后，把页面日期回写给 ViewModel。
            LaunchedEffect(viewMode, pagerState) {
                snapshotFlow { pagerState.settledPage }.collect { page ->
                    onPagerSettled(viewMode, page)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pageHeight),
                userScrollEnabled = !batchMode,
                pageSpacing = 8.dp
            ) { page ->
                val pageDate = CalendarPager.dateForPage(viewMode, page, viewDate)
                when (viewMode) {
                    CalendarViewMode.MONTH -> {
                        val pageMonth = YearMonth.from(pageDate)
                        val cells = remember(pageMonth, shiftMap, typeById) {
                            buildMonthCells(pageMonth, shiftMap, typeById)
                        }
                        Card(
                            modifier = Modifier.fillMaxSize(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            MonthCalendar(
                                month = pageMonth,
                                cells = cells,
                                selectedDate = selectedDate.takeIf { !batchMode },
                                onSelect = onDateClick,
                                batchSelectedDates = batchSelectedLocalDates,
                                selectionMode = batchMode,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    CalendarViewMode.WEEK -> {
                        val weekStart = pageDate.with(
                            TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
                        )
                        WeekCalendar(
                            weekStart = weekStart,
                            shiftMap = shiftMap,
                            typeById = typeById,
                            selectedDate = selectedDate.takeIf { !batchMode },
                            batchSelectedDates = batchSelectedLocalDates,
                            selectionMode = batchMode,
                            onDateClick = onDateClick,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    CalendarViewMode.DAY -> {
                        DayCalendar(
                            date = pageDate,
                            shifts = shiftMap[pageDate.toKey()].orEmpty(),
                            typeById = typeById,
                            isSelected = !batchMode && pageDate == selectedDate,
                            isBatchSelected = pageDate in batchSelectedLocalDates,
                            selectionMode = batchMode,
                            onDateClick = onDateClick,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

internal fun buildMonthCells(
    month: YearMonth,
    shiftMap: Map<String, List<ShiftEntity>>,
    typeById: Map<Long, ShiftTypeEntity>
): List<DayCell> {
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1 // 周一起始
    val gridStart = first.minusDays(offset.toLong())
    return (0 until 42).map { i ->
        val date = gridStart.plusDays(i.toLong())
        val entries = shiftMap[date.toKey()].orEmpty().mapNotNull { shift ->
            typeById[shift.shiftTypeId]?.let { DayEntry(it.name, Color(it.color)) }
        }
        DayCell(
            date = date,
            inMonth = YearMonth.from(date) == month,
            entries = entries,
            holiday = HolidayCalendar.of(date.toKey())
        )
    }
}

/** 周视图：周一至周日 7 行，班次名称以横向色块并排展示（最多 2 条 + 超出数量）。 */
@Composable
private fun WeekCalendar(
    weekStart: LocalDate,
    shiftMap: Map<String, List<ShiftEntity>>,
    typeById: Map<Long, ShiftTypeEntity>,
    selectedDate: LocalDate?,
    batchSelectedDates: Set<LocalDate>,
    selectionMode: Boolean,
    onDateClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val isDark = isAppInDarkTheme()
    val shiftBackgroundAlpha = if (isDark) 0.34f else 0.16f
    val shiftBorderAlpha = if (isDark) 0.82f else 0.55f

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            (0..6).forEach { offset ->
                val date = weekStart.plusDays(offset.toLong())
                val isToday = date == today
                val isSelected = date == selectedDate
                val isBatchSelected = date in batchSelectedDates
                val holiday = HolidayCalendar.of(date.toKey())
                val dayShifts = shiftMap[date.toKey()].orEmpty().sortedWith(
                    compareBy<ShiftEntity> { sortableStartTime(it.startTime) }
                        .thenBy { it.id }
                )
                val visibleShifts = dayShifts.take(2)
                val extraCount = (dayShifts.size - 2).coerceAtLeast(0)
                val shape = RoundedCornerShape(10.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(43.dp)
                        .clip(shape)
                        .background(
                            when {
                                isBatchSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
                            }
                        )
                        .border(
                            width = if (isBatchSelected || isSelected) 1.5.dp else 0.dp,
                            color = when {
                                isBatchSelected || isSelected -> MaterialTheme.colorScheme.primary
                                else -> Color.Transparent
                            },
                            shape = shape
                        )
                        .clickable { onDateClick(date) }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.width(62.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "周${WEEKDAY_LABELS[offset]}",
                                fontSize = 12.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected || isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (holiday != null) {
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = if (holiday.isOffDay) "休" else "班",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (holiday.isOffDay) Color(0xFFE53935)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "${date.monthValue}/${date.dayOfMonth}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (visibleShifts.isEmpty()) {
                            Text(
                                text = "休",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            visibleShifts.forEach { shift ->
                                val type = typeById[shift.shiftTypeId]
                                val isRest = type == null ||
                                    !CycleScheduler.isWorkType(type) ||
                                    type.name.contains("休息")
                                val label = when {
                                    type == null -> "班"
                                    isRest -> "休"
                                    else -> type.name.trim().ifBlank { "班" }
                                }
                                val color = type?.let { Color(it.color) } ?: Color(0xFF607D8B)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(color.copy(alpha = shiftBackgroundAlpha))
                                        .border(
                                            1.dp,
                                            color.copy(alpha = shiftBorderAlpha),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (extraCount > 0) {
                                Text(
                                    text = "+$extraCount",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (selectionMode && isBatchSelected) {
                            Text(
                                text = "✓",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 日视图：突出当天日期，并把当天全部班次横向排列出来。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayCalendar(
    date: LocalDate,
    shifts: List<ShiftEntity>,
    typeById: Map<Long, ShiftTypeEntity>,
    isSelected: Boolean,
    isBatchSelected: Boolean,
    selectionMode: Boolean,
    onDateClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val holiday = HolidayCalendar.of(date.toKey())
    val restReason = CycleScheduler.restReason(date)
    val sortedShifts = remember(shifts) {
        shifts.sortedWith(
            compareBy<ShiftEntity> { sortableStartTime(it.startTime) }
                .thenBy { it.id }
        )
    }
    val shape = RoundedCornerShape(12.dp)
    val isDark = isAppInDarkTheme()
    val shiftBackgroundAlpha = if (isDark) 0.34f else 0.16f
    val shiftBorderAlpha = if (isDark) 0.82f else 0.55f

    Card(
        modifier = modifier
            .clip(shape)
            .border(
                width = if (isBatchSelected || isSelected) 2.dp else 0.dp,
                color = when {
                    isBatchSelected || isSelected -> MaterialTheme.colorScheme.primary
                    else -> Color.Transparent
                },
                shape = shape
            )
            .clickable(enabled = selectionMode) { onDateClick(date) },
        colors = CardDefaults.cardColors(
            containerColor = when {
                isBatchSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${date.monthValue} 月 ${date.dayOfMonth} 日",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${date.year} 年 · 周${WEEKDAY_LABELS[date.dayOfWeek.value - 1]}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when {
                    selectionMode && isBatchSelected -> Text(
                        text = "✓ 已选",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    date == today && !selectionMode -> Text(
                        text = "今天",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (holiday != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (holiday.isOffDay) "🎉 法定节假日 · ${holiday.name}"
                    else "💼 调休上班日 · ${holiday.name}",
                    fontSize = 12.sp,
                    color = if (holiday.isOffDay) Color(0xFFE53935)
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "当天班次",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))

            if (sortedShifts.isEmpty()) {
                Text(
                    text = "未排班" + if (restReason.isNotBlank()) "（$restReason · 休息）" else "",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sortedShifts.forEach { shift ->
                        val type = typeById[shift.shiftTypeId]
                        val color = type?.let { Color(it.color) } ?: Color(0xFF607D8B)
                        val label = type?.name ?: "已删除的班次"
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(color.copy(alpha = shiftBackgroundAlpha))
                                .border(1.dp, color.copy(alpha = shiftBorderAlpha), RoundedCornerShape(10.dp))
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun sortableStartTime(startTime: String): String =
    if (startTime.isBlank() || startTime == "-") "99:99" else startTime
