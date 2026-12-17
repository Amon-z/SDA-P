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
     * 计算触发时刻落在 [from, from + days) 这个触发窗口内的所有提醒。
     *
     * 注意窗口按「提醒实际触发时间」判断，而不是按班次日期截断。
     * 自定义提前量最长可达 7 天，因此即使班次在窗口最后一天之后，
     * 只要提前触发的时刻仍落在窗口内，也应该被排入计划。
     *
     * @param shifts   排班数据（可以包含窗口外的记录，内部会按触发窗口过滤）
     * @param types    班次类型（用于取名称与开始时间）
     * @param rules    提醒规则，key = 班次类型 id
     * @param from     触发窗口起始日期（含）
     * @param days     触发窗口天数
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
        val safeDays = days.toLong().coerceAtLeast(1)
        val windowStartMillis = from.atStartOfDay(zone).toInstant().toEpochMilli()
        // 使用「窗口结束次日 00:00」作为排他上界，避免夏令时导致手工加 24 小时产生偏差。
        val windowEndExclusiveMillis = from.plusDays(safeDays).atStartOfDay(zone).toInstant().toEpochMilli()
        val notBeforeMillis = maxOf(nowMillis, windowStartMillis - 1)

        // 最长提前量可能把窗口外几天的班次拉进触发窗口，查询范围需要相应外扩。
        val maxLeadMinutes = rules.values.asSequence()
            .filter { it.enabled }
            .map { it.leadMinutes.coerceAtLeast(0) }
            .maxOrNull() ?: 0
        val extraDays = (maxLeadMinutes + ReminderLeadTime.MINUTES_PER_DAY - 1) /
            ReminderLeadTime.MINUTES_PER_DAY
        val maxShiftDate = from.plusDays(safeDays - 1 + extraDays.toLong())

        return shifts.asSequence()
            .filter { it.date >= from.toString() && it.date <= maxShiftDate.toString() }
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
                if (triggerAt <= notBeforeMillis || triggerAt >= windowEndExclusiveMillis) {
                    return@mapNotNull null
                }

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
