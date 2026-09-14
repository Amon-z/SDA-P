package com.schedule.assistant.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.schedule.assistant.core.WorkHours
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.IntensityReport
import com.schedule.assistant.domain.StatsResult
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 生成 PDF 月报（使用系统自带的 PdfDocument，不引入任何第三方库）。
 *
 * 版式：标题 → 汇总 → 强度分析 → 明细表格（自动分页，页脚带页码）
 */
class PdfReportWriter(private val context: Context) {

    private val pageWidth = 595   // A4 @72dpi
    private val pageHeight = 842
    private val margin = 36f

    private val titlePaint = Paint().apply {
        color = Color.parseColor("#111827"); textSize = 20f; isFakeBoldText = true
    }
    private val subPaint = Paint().apply {
        color = Color.parseColor("#6B7280"); textSize = 10f
    }
    private val sectionPaint = Paint().apply {
        color = Color.parseColor("#2196F3"); textSize = 12f; isFakeBoldText = true
    }
    private val bodyPaint = Paint().apply {
        color = Color.parseColor("#111827"); textSize = 10f
    }
    private val headPaint = Paint().apply {
        color = Color.parseColor("#374151"); textSize = 10f; isFakeBoldText = true
    }
    private val linePaint = Paint().apply {
        color = Color.parseColor("#E5E7EB"); strokeWidth = 0.8f
    }

    fun write(
        file: File,
        rangeLabel: String,
        shifts: List<ShiftEntity>,
        types: List<ShiftTypeEntity>,
        stats: StatsResult,
        intensity: IntensityReport?
    ) {
        val doc = PdfDocument()
        val byId = types.associateBy { it.id }
        val rows = shifts.sortedBy { it.date }

        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNo).create())
        var canvas = page.canvas
        var y = margin + 24f

        // ---- 抬头 ----
        canvas.drawText("排班助手 · 排班月报", margin, y, titlePaint)
        y += 16f
        canvas.drawText(
            "$rangeLabel    导出时间 " +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
            margin, y, subPaint
        )
        y += 20f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 22f

        // ---- 汇总 ----
        canvas.drawText("工时汇总", margin, y, sectionPaint)
        y += 18f
        fun summaryLine(text: String) {
            canvas.drawText(text, margin, y, bodyPaint)
            y += 16f
        }
        summaryLine("排班条数：${stats.totalShifts} 条（覆盖 ${stats.days} 天，其中 ${stats.workedShifts} 条计入工时）")
        summaryLine("总工时：${ShiftExporter.formatHours(stats.totalHours)} 小时　平均每班：${ShiftExporter.formatHours(stats.averageHours)} 小时")
        stats.longest?.let { summaryLine("最长班次：${ShiftExporter.formatHours(it.hours)} 小时（${it.date}）") }
        stats.shortest?.let { summaryLine("最短班次：${ShiftExporter.formatHours(it.hours)} 小时（${it.date}）") }

        y += 6f
        canvas.drawText("班次分布", margin, y, sectionPaint)
        y += 18f
        stats.countByType.forEach { (typeId, count) ->
            val name = byId[typeId]?.name ?: "已删除的班次"
            val pct = if (stats.totalShifts == 0) 0 else count * 100 / stats.totalShifts
            summaryLine("$name：$count 条（$pct%）")
        }

        // ---- 强度分析 ----
        if (intensity != null) {
            y += 6f
            canvas.drawText("强度分析", margin, y, sectionPaint)
            y += 18f
            summaryLine("上班 ${intensity.workDays} 天 / 休息 ${intensity.restDays} 天；最长连续上班 ${intensity.longestWorkStreak} 天")
            summaryLine("夜班 ${intensity.nightShiftDays} 天；最长连续夜班 ${intensity.longestNightStreak} 天")
            intensity.shortestRestHours?.let {
                summaryLine("最短休息间隔：${ShiftExporter.formatHours(it)} 小时")
            }
        }

        // ---- 明细表格 ----
        y += 12f
        canvas.drawText("排班明细", margin, y, sectionPaint)
        y += 16f

        val colDate = margin
        val colWeek = margin + 78f
        val colType = margin + 118f
        val colTime = margin + 208f
        val colHours = margin + 320f
        val colNote = margin + 372f

        fun drawTableHead() {
            canvas.drawText("日期", colDate, y, headPaint)
            canvas.drawText("星期", colWeek, y, headPaint)
            canvas.drawText("班次", colType, y, headPaint)
            canvas.drawText("时间", colTime, y, headPaint)
            canvas.drawText("工时", colHours, y, headPaint)
            canvas.drawText("备注", colNote, y, headPaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
        }
        drawTableHead()

        rows.forEach { shift ->
            if (y > pageHeight - margin - 30f) {
                // 翻页
                canvas.drawText("第 $pageNo 页", pageWidth - margin - 40f, pageHeight - 20f, subPaint)
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNo).create())
                canvas = page.canvas
                y = margin + 24f
                drawTableHead()
            }
            val hours = WorkHours.of(shift.startTime, shift.endTime)
            canvas.drawText(shift.date, colDate, y, bodyPaint)
            canvas.drawText(ShiftExporter.weekdayOf(shift.date), colWeek, y, bodyPaint)
            canvas.drawText(truncate(byId[shift.shiftTypeId]?.name ?: "已删除", 6), colType, y, bodyPaint)
            val timeText = "${dash(shift.startTime)}-${dash(shift.endTime)}"
            canvas.drawText(timeText, colTime, y, bodyPaint)
            canvas.drawText(if (hours > 0) ShiftExporter.formatHours(hours) else "-", colHours, y, bodyPaint)
            canvas.drawText(truncate(shift.note, 12), colNote, y, bodyPaint)
            y += 15f
        }

        canvas.drawText("第 $pageNo 页", pageWidth - margin - 40f, pageHeight - 20f, subPaint)
        doc.finishPage(page)

        file.parentFile?.mkdirs()
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
    }

    private fun dash(value: String): String = if (value.isBlank() || value == "-") "--" else value

    private fun truncate(value: String, max: Int): String =
        if (value.length <= max) value else value.take(max - 1) + "…"
}
