package com.schedule.assistant.core

import kotlin.math.abs

/**
 * 工时计算（口径与原版本保持一致，迁移时不允许改变行为）：
 * - 起止时间相同 → 视为 24 小时工作制
 * - 结束时间早于开始时间 → 跨天，自动加 24 小时
 * - 结束时间为 00:00 → 按 23:59 计算
 * - 时间为空或 "-" → 不计工时（如休息日）
 */
object WorkHours {

    private val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    /** 校验 "HH:mm" 格式 */
    fun isTime(value: String?): Boolean = value != null && TIME_REGEX.matches(value)

    /** 计算一次排班的工时（小时），不计工时返回 0 */
    fun of(start: String?, end: String?): Double {
        if (!isTime(start) || !isTime(end)) return 0.0
        if (start == end) return 24.0
        val s = toMinutes(start!!)
        val e = toMinutes(if (end == "00:00") "23:59" else end!!)
        var diff = e - s
        if (diff < 0) diff += 24 * 60
        return diff / 60.0
    }

    private fun toMinutes(time: String): Int {
        val parts = time.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    /** 工时展示：整数不带小数点，小数保留一位 */
    fun format(hours: Double): String {
        val rounded = Math.round(hours * 10) / 10.0
        return if (abs(rounded - rounded.toLong()) < 0.05) "${rounded.toLong()} 小时" else "$rounded 小时"
    }
}
