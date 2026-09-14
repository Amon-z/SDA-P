package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 某一天按「周期 + 休息日 + 权重」推导出来的结果。
 *
 * reason 是给界面显示的一句话，解释"这天为什么这么排"。
 */
sealed interface DayPlan {
    data class Work(
        val typeId: Long,
        val name: String,
        val startTime: String,
        val endTime: String,
        val reason: String
    ) : DayPlan

    data class Rest(val reason: String) : DayPlan
}

/** 一次铺排的结果统计 */
data class CyclePlan(
    val shifts: List<ShiftEntity>,
    /** 排到班的天数 */
    val workDays: Int,
    /** 休息的天数 */
    val restDays: Int,
    /** 其中本来周末/法定节假日休息、但因为排班权重更高而照常上班的天数 */
    val workedOnRestDays: Int,
    /** 区间总天数（超限时为实际天数，shifts 为空） */
    val days: Int
)

/**
 * 周期排班（核心逻辑，纯函数，可单测）。
 *
 * 规则：
 * 1. **周期**：给定"每天一个班次（或休息）"的序列 + 周期起点，任意一天属于周期第几天由
 *    `(date - anchor) mod cycleLength` 决定，起点前后都能正确推算。
 * 2. **休息日**：周末（周六/周日）与法定节假日；调休上班日不算休息日。
 * 3. **权重**：同一天既有排班又是休息日时，权重大的生效；相等按休息算。
 *    班次权重来自 [ShiftTypeEntity.weight]（默认 2），休息日权重默认 1 —— 所以默认排班盖过周末。
 */
object CycleScheduler {

    /** 单次铺排的最大天数（约 3 个月） */
    const val MAX_DAYS = 92

    /** 休息日默认权重 */
    const val DEFAULT_REST_WEIGHT = 1

    fun dayCount(start: LocalDate, end: LocalDate): Int =
        if (end.isBefore(start)) 0 else (ChronoUnit.DAYS.between(start, end) + 1).toInt()

    /** 某一天在周期中的下标（0 起），自动处理负数取模 */
    fun indexInCycle(date: LocalDate, anchor: LocalDate, cycleLength: Int): Int {
        if (cycleLength <= 0) return 0
        val offset = ChronoUnit.DAYS.between(anchor, date)
        return (((offset % cycleLength) + cycleLength) % cycleLength).toInt()
    }

    /**
     * 是否算工时。
     * 时间留空（"-"）的类型只是占位（例如内置的"休息"），不参与排班与权重比较。
     */
    fun isWorkType(type: ShiftTypeEntity): Boolean =
        type.startTime != "-" && type.endTime != "-" &&
            type.startTime.isNotBlank() && type.endTime.isNotBlank()

    /**
     * 这天是不是休息日。
     *
     * @param restOn false 表示用户关掉了"周末与法定节假日休息"，此时没有任何休息日
     */
    fun isRestDay(
        date: LocalDate,
        restOn: Boolean = true,
        holiday: (String) -> HolidayInfo? = HolidayCalendar::of
    ): Boolean {
        if (!restOn) return false
        holiday(date.toString())?.let { return it.isOffDay }   // 法定放假如休；调休上班日按上班日
        return date.dayOfWeek.value >= 6                       // 6 = 周六，7 = 周日
    }

    /** 休息日的中文说明；不是休息日返回空串 */
    fun restReason(
        date: LocalDate,
        restOn: Boolean = true,
        holiday: (String) -> HolidayInfo? = HolidayCalendar::of
    ): String {
        if (!restOn) return ""
        val h = holiday(date.toString())
        if (h != null) return if (h.isOffDay) "法定节假日（${h.name}）" else ""
        return when (date.dayOfWeek.value) {
            6 -> "周六"
            7 -> "周日"
            else -> ""
        }
    }

    /** 推导某一天：上班还是休息，以及为什么 */
    fun resolve(
        date: LocalDate,
        anchor: LocalDate,
        sequence: List<Long?>,
        types: List<ShiftTypeEntity>,
        restOn: Boolean = true,
        restWeight: Int = DEFAULT_REST_WEIGHT,
        holiday: (String) -> HolidayInfo? = HolidayCalendar::of
    ): DayPlan {
        val index = indexInCycle(date, anchor, sequence.size)
        val type = sequence.getOrNull(index)?.let { id -> types.firstOrNull { it.id == id } }
        val isRest = isRestDay(date, restOn, holiday)

        if (type == null || !isWorkType(type)) {
            val reason = restReason(date, restOn, holiday)
            return DayPlan.Rest(if (reason.isNotBlank()) "$reason 休息" else "周期第 ${index + 1} 天休息")
        }
        if (!isRest) {
            return DayPlan.Work(type.id, type.name, type.startTime, type.endTime, "周期排班（第 ${index + 1} 天）")
        }
        val why = restReason(date, restOn, holiday)
        return if (type.weight > restWeight) {
            DayPlan.Work(
                type.id, type.name, type.startTime, type.endTime,
                "${type.name} 权重 ${type.weight} > 休息日权重 $restWeight，$why 照排"
            )
        } else {
            DayPlan.Rest("${type.name} 权重 ${type.weight} ≤ 休息日权重 $restWeight，让位给$why")
        }
    }

    /**
     * 按周期铺满区间。
     *
     * 超过 [MAX_DAYS] 或参数非法时返回空排班（days 仍返回实际天数，供界面提示）。
     */
    fun generate(
        start: LocalDate,
        end: LocalDate,
        anchor: LocalDate,
        sequence: List<Long?>,
        types: List<ShiftTypeEntity>,
        restOn: Boolean = true,
        restWeight: Int = DEFAULT_REST_WEIGHT,
        holiday: (String) -> HolidayInfo? = HolidayCalendar::of
    ): CyclePlan {
        if (sequence.isEmpty() || end.isBefore(start)) return CyclePlan(emptyList(), 0, 0, 0, 0)
        val days = dayCount(start, end)
        if (days > MAX_DAYS) return CyclePlan(emptyList(), 0, 0, 0, days)

        val shifts = ArrayList<ShiftEntity>(days)
        var restDays = 0
        var workedOnRestDays = 0
        var date = start
        val now = System.currentTimeMillis()
        while (!date.isAfter(end)) {
            when (val plan = resolve(date, anchor, sequence, types, restOn, restWeight, holiday)) {
                is DayPlan.Work -> {
                    shifts += ShiftEntity(
                        id = 0,
                        date = date.toString(),
                        shiftTypeId = plan.typeId,
                        startTime = plan.startTime,
                        endTime = plan.endTime,
                        note = "",
                        updatedAt = now
                    )
                    if (isRestDay(date, restOn, holiday)) workedOnRestDays++
                }
                is DayPlan.Rest -> restDays++
            }
            date = date.plusDays(1)
        }
        return CyclePlan(shifts, shifts.size, restDays, workedOnRestDays, days)
    }

    /** 内置班制预设：名称 + 周期序列（用班次类型名称描述，落库时再映射成 id） */
    data class Preset(val name: String, val cycle: List<String?>)

    val PRESETS: List<Preset> = listOf(
        Preset("做五休二", listOf("早班", "早班", "早班", "早班", "早班", null, null)),
        Preset("白白夜夜休休", listOf("早班", "早班", "夜班", "夜班", null, null)),
        Preset("做二休二", listOf("早班", "早班", null, null)),
        Preset("上二休一", listOf("早班", "早班", null)),
        Preset("做一休一", listOf("早班", null))
    )

    /** 把预设的名称序列映射成班次类型 id 序列；找不到的类型用 null 占位 */
    fun mapPresetToIds(preset: Preset, types: List<ShiftTypeEntity>): List<Long?> =
        preset.cycle.map { name -> name?.let { n -> types.firstOrNull { it.name == n }?.id } }

    /** 用班次类型名称描述一个周期序列，便于界面展示（如「早/早/夜/夜/休/休」） */
    fun describe(sequence: List<Long?>, types: List<ShiftTypeEntity>): String {
        if (sequence.isEmpty()) return "（空）"
        val byId = types.associateBy { it.id }
        return sequence.joinToString(" / ") { id ->
            if (id == null) "休" else (byId[id]?.name ?: "?")
        }
    }
}
