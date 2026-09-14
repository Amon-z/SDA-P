package com.schedule.assistant.export

import com.schedule.assistant.core.WorkHours
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 导出工具（纯逻辑部分）。
 *
 * CSV 需要带 UTF-8 BOM，否则 Excel 打开中文会乱码——这是最常见的"导出的表全是问号"的原因。
 */
object ShiftExporter {

    private val weekdayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun toCsv(
        shifts: List<ShiftEntity>,
        types: List<ShiftTypeEntity>,
        rangeLabel: String
    ): String {
        val byId = types.associateBy { it.id }
        val sb = StringBuilder()
        sb.append('\uFEFF') // BOM
        sb.append("排班明细,").append(csvField(rangeLabel)).append('\n')
        sb.append('\n')
        sb.append("日期,星期,班次类型,开始时间,结束时间,工时(小时),备注\n")
        shifts.sortedBy { it.date }.forEach { shift ->
            val date = runCatching { LocalDate.parse(shift.date) }.getOrNull()
            val weekday = date?.let { weekdayNames[it.dayOfWeek.value - 1] } ?: ""
            val hours = WorkHours.of(shift.startTime, shift.endTime)
            sb.append(csvField(shift.date)).append(',')
                .append(csvField(weekday)).append(',')
                .append(csvField(byId[shift.shiftTypeId]?.name ?: "已删除的班次")).append(',')
                .append(csvField(shift.startTime)).append(',')
                .append(csvField(shift.endTime)).append(',')
                .append(csvField(if (hours > 0) formatHours(hours) else "0")).append(',')
                .append(csvField(shift.note))
                .append('\n')
        }
        return sb.toString()
    }

    /** CSV 字段转义：含逗号/引号/换行时用双引号包裹 */
    private fun csvField(value: String): String {
        val v = value ?: ""
        return if (v.contains(',') || v.contains('"') || v.contains('\n')) {
            "\"" + v.replace("\"", "\"\"") + "\""
        } else v
    }

    fun formatHours(hours: Double): String {
        val rounded = Math.round(hours * 10) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }

    fun weekdayOf(dateKey: String): String {
        val date = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: return ""
        return weekdayNames[date.dayOfWeek.value - 1]
    }

    val fileNameFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
}
