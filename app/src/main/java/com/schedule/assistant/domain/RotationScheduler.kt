package com.schedule.assistant.domain

import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 一键排班的结果（排班 + 被跳过的天数统计） */
data class RotationPlan(
    val shifts: List<ShiftEntity>,
    val skippedHolidays: Int,
    val dayCount: Int
)

/**
 * 轮班周期计算（纯逻辑，可单测）。
 *
 * 给定"周期序列 + 锚点日期"，任意一天属于周期中的第几天由
 * `(date - anchor) mod cycleLength` 决定；锚点之前与之后都能正确推算。
 */
object RotationScheduler {

    /** 单次生成的最大天数（约 3 个月） */
    const val MAX_DAYS = 92

    /** 某一天在周期中的下标（0 起），自动处理负数取模 */
    fun indexInCycle(date: LocalDate, anchor: LocalDate, cycleLength: Int): Int {
        if (cycleLength <= 0) return 0
        val offset = ChronoUnit.DAYS.between(anchor, date)
        return (((offset % cycleLength) + cycleLength) % cycleLength).toInt()
    }

    fun dayCount(start: LocalDate, end: LocalDate): Int =
        if (end.isBefore(start)) 0 else (ChronoUnit.DAYS.between(start, end) + 1).toInt()

    /**
     * 按模板生成区间内的排班。
     *
     * @param skipHolidays true 时跳过法定节假日（调休上班日仍然排班）
     */
    fun generate(
        start: LocalDate,
        end: LocalDate,
        pattern: RotationPatternEntity,
        types: List<ShiftTypeEntity>,
        skipHolidays: Boolean = pattern.skipHolidays,
        holidayCheck: (String) -> Boolean = { HolidayCalendar.isHoliday(it) }
    ): RotationPlan {
        val length = pattern.cycleLength
        if (length == 0) return RotationPlan(emptyList(), 0, 0)
        if (end.isBefore(start)) return RotationPlan(emptyList(), 0, 0)
        val days = dayCount(start, end)
        if (days > MAX_DAYS) return RotationPlan(emptyList(), 0, days)

        val anchor = runCatching { LocalDate.parse(pattern.anchorDate) }.getOrNull()
            ?: return RotationPlan(emptyList(), 0, days)
        val typeById = types.associateBy { it.id }

        val shifts = mutableListOf<ShiftEntity>()
        var skipped = 0
        var date = start
        while (!date.isAfter(end)) {
            val typeId = pattern.sequence.getOrNull(indexInCycle(date, anchor, length))
            val type = typeId?.let { typeById[it] }
            if (type == null) {
                date = date.plusDays(1)
                continue
            }
            if (skipHolidays && holidayCheck(date.toString())) {
                skipped++
                date = date.plusDays(1)
                continue
            }
            shifts += ShiftEntity(
                id = 0,
                date = date.toString(),
                shiftTypeId = type.id,
                startTime = type.startTime,
                endTime = type.endTime,
                note = "",
                updatedAt = System.currentTimeMillis()
            )
            date = date.plusDays(1)
        }
        return RotationPlan(shifts, skipped, days)
    }

    /** 内置班制预设：名称 + 周期序列（用班次类型名称描述，落库时再映射成 id） */
    data class Preset(val name: String, val cycle: List<String?>)

    val PRESETS: List<Preset> = listOf(
        Preset("白白夜夜休休", listOf("早班", "早班", "夜班", "夜班", "休息", "休息")),
        Preset("做二休二", listOf("早班", "早班", "休息", "休息")),
        Preset("上二休一", listOf("早班", "早班", "休息")),
        Preset("三班两运转", listOf("早班", "夜班", "休息")),
        Preset("常白班", listOf("早班", "早班", "早班", "早班", "早班", "休息", "休息"))
    )

    /** 把预设的名称序列映射成班次类型 id 序列；找不到的类型用 null 占位 */
    fun mapPresetToIds(preset: Preset, types: List<ShiftTypeEntity>): List<Long?> =
        preset.cycle.map { name ->
            name?.let { n -> types.firstOrNull { it.name == n }?.id }
        }

    /** 用班次类型名称描述一个周期序列，便于界面展示（如「早/早/夜/夜/休/休」） */
    fun describe(sequence: List<Long?>, types: List<ShiftTypeEntity>): String {
        if (sequence.isEmpty()) return "（空）"
        val byId = types.associateBy { it.id }
        return sequence.joinToString(" ") { id ->
            if (id == null) "·" else (byId[id]?.name ?: "?")
        }
    }
}
