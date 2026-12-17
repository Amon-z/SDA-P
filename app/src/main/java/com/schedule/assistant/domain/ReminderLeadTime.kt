package com.schedule.assistant.domain

/**
 * 班次提醒的提前量规则与展示格式。
 *
 * 数据库里统一存分钟数，界面上按「天 / 小时 / 分钟」展示与编辑。
 * 上限 7 天，足够覆盖提前一天、提前一天三小时等自定义场景。
 */
object ReminderLeadTime {
    const val MINUTES_PER_HOUR = 60
    const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 7 * MINUTES_PER_DAY

    /** 常用预设：10 分钟到 1 天 3 小时。 */
    val PRESETS: List<Int> = listOf(
        10,
        15,
        30,
        60,
        90,
        120,
        MINUTES_PER_DAY,
        MINUTES_PER_DAY + 3 * MINUTES_PER_HOUR
    )

    fun clamp(minutes: Int): Int = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun isValid(minutes: Int): Boolean = minutes in MIN_MINUTES..MAX_MINUTES

    /** 把分钟数转成中文可读文本，例如 1620 -> "1 天 3 小时"。 */
    fun format(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        if (safe == 0) return "不提前"

        val days = safe / MINUTES_PER_DAY
        val hours = (safe % MINUTES_PER_DAY) / MINUTES_PER_HOUR
        val mins = safe % MINUTES_PER_HOUR

        return buildList {
            if (days > 0) add("$days 天")
            if (hours > 0) add("$hours 小时")
            if (mins > 0) add("$mins 分钟")
        }.joinToString(" ")
    }

    /** 自定义输入的校验与换算；非法输入返回 null。 */
    fun totalMinutes(days: Int, hours: Int, minutes: Int): Int? {
        if (days < 0 || hours < 0 || minutes < 0) return null
        val total = days * MINUTES_PER_DAY + hours * MINUTES_PER_HOUR + minutes
        return total.takeIf(::isValid)
    }
}
