package com.schedule.assistant.domain

import com.schedule.assistant.core.WorkHours
import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 一次将要发生的提醒（已算好绝对触发时刻） */
data class ReminderOccurrence(
    /** 排班记录主键：一天多条时用它区分彼此，也用于生成稳定的 requestCode */
    val shiftId: Long,
    /** 班次所在日期 yyyy-MM-dd */
    val shiftDate: String,
    /** 班次类型 id */
    val shiftTypeId: Long,
    /** 班次类型名称（展示用） */
    val shiftTypeName: String,
    /** 班次开始时间 HH:mm */
    val shiftStartTime: String,
    /** 提前多少分钟提醒 */
    val leadMinutes: Int,
    /** 实际触发时刻（毫秒时间戳） */
    val triggerAtMillis: Long
) : Comparable<ReminderOccurrence> {
    override fun compareTo(other: ReminderOccurrence): Int =
        triggerAtMillis.compareTo(other.triggerAtMillis)

    /** 触发时刻文本，如 09-11 07:00 */
    fun triggerText(zone: ZoneId = ZoneId.systemDefault()): String =
        java.time.Instant.ofEpochMilli(triggerAtMillis)
            .atZone(zone)
            .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
}

/**
 * 提醒计算引擎（纯逻辑，不依赖 Android 框架，便于单元测试）。
 *
 * 规则：**提醒跟着班次走，而不是跟着星期走**——
 * 某个班次类型配置了「提前 N 分钟」，则凡是排了该类型的那一天，都会在班次开始前 N 分钟触发一次。
 * 这解决了原版本"排班改了闹钟不跟着变"的核心问题。
 */
object ReminderPlanner {

    /**
     * 计算 [from, from + days) 区间内所有将要触发的提醒。
     *
     * @param shifts   区间内的排班
     * @param types    班次类型（用于取名称与开始时间）
     * @param rules    提醒规则，key = 班次类型 id
     * @param from     起始日期（含）
     * @param days     向后计算的天数
     * @param nowMillis 当前时刻，早于它的提醒会被过滤掉
     */
    fun plan(
        shifts: List<ShiftEntity>,
        types: List<ShiftTypeEntity>,
        rules: Map<Long, ReminderRuleEntity>,
        from: LocalDate,
        days: Int,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<ReminderOccurrence> {
        val typeById = types.associateBy { it.id }
        val endDate = from.plusDays(days.toLong().coerceAtLeast(1) - 1)

        return shifts.asSequence()
            .filter { it.date >= from.toString() && it.date <= endDate.toString() }
            .mapNotNull { shift ->
                val rule = rules[shift.shiftTypeId] ?: return@mapNotNull null
                if (!rule.enabled) return@mapNotNull null
                val type = typeById[shift.shiftTypeId] ?: return@mapNotNull null
                // 优先用班次自身的时间，缺失时回落到类型的默认时间
                val startText = shift.startTime.takeIf { WorkHours.isTime(it) }
                    ?: type.startTime.takeIf { WorkHours.isTime(it) }
                    ?: return@mapNotNull null

                val triggerAt = triggerMillis(shift.date, startText, rule.leadMinutes, zone)
                    ?: return@mapNotNull null
                if (triggerAt <= nowMillis) return@mapNotNull null

                ReminderOccurrence(
                    shiftId = shift.id,
                    shiftDate = shift.date,
                    shiftTypeId = type.id,
                    shiftTypeName = type.name,
                    shiftStartTime = startText,
                    leadMinutes = rule.leadMinutes,
                    triggerAtMillis = triggerAt
                )
            }
            .sorted()
            .toList()
    }

    /** 计算某天某班次提前 N 分钟的绝对触发时刻；日期或时间非法时返回 null */
    fun triggerMillis(
        date: String,
        startTime: String,
        leadMinutes: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!WorkHours.isTime(startTime)) return null
        return try {
            val day = LocalDate.parse(date)
            val time = LocalTime.parse(startTime)
            LocalDateTime.of(day, time)
                .minusMinutes(leadMinutes.coerceAtLeast(0).toLong())
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        } catch (e: Exception) {
            null
        }
    }
}
