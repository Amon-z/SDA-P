package com.schedule.assistant.export

import android.content.Context
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.content.FileProvider
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.domain.IntensityReport
import com.schedule.assistant.domain.StatsResult
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 导出与分享：文件写到应用私有目录（不需要任何存储权限），再通过 FileProvider 交给系统分享。
 */
@Singleton
class ExportManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private fun exportDir(): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "exports").apply { mkdirs() }

    fun exportCsv(
        shifts: List<ShiftEntity>,
        types: List<ShiftTypeEntity>,
        rangeLabel: String
    ): File {
        val file = File(exportDir(), "排班明细-${LocalDate.now().format(ShiftExporter.fileNameFormatter)}.csv")
        file.writeText(ShiftExporter.toCsv(shifts, types, rangeLabel))
        return file
    }

    fun exportPdf(
        shifts: List<ShiftEntity>,
        types: List<ShiftTypeEntity>,
        stats: StatsResult,
        intensity: IntensityReport?,
        rangeLabel: String
    ): File {
        val file = File(exportDir(), "排班月报-${LocalDate.now().format(ShiftExporter.fileNameFormatter)}.pdf")
        PdfReportWriter(context).write(file, rangeLabel, shifts, types, stats, intensity)
        return file
    }

    /**
     * 调起系统分享。
     * @return true 表示成功调起分享面板；false 表示设备上没有可接收分享的应用
     *（文件已经导出成功，用户可以改用其它方式取文件）
     */
    fun share(file: File, mimeType: String): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "导出排班").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        // 先判断有没有能接收分享的应用：没有就直接返回 false，
        // 让界面提示"文件已导出到某处"，而不是弹一个"没有任何应用可执行此操作"的系统提示
        if (intent.resolveActivity(context.packageManager) == null) return false
        return try {
            context.startActivity(chooser)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
