package com.schedule.assistant.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** 项目内统一的日期格式：yyyy-MM-dd（与数据库存储格式一致） */
val ISO_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

/** 本地日期 → 数据库字符串 */
fun LocalDate.toKey(): String = format(ISO_DAY)

/** 数据库字符串 → 本地日期 */
fun String.toLocalDate(): LocalDate = LocalDate.parse(this, ISO_DAY)

/** 月份首末日（闭区间，用于查询某个月的班次） */
fun YearMonth.startKey(): String = atDay(1).toKey()
fun YearMonth.endKey(): String = atEndOfMonth().toKey()

/** 中文星期简写，索引 0=周一 … 6=周日 */
val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")
