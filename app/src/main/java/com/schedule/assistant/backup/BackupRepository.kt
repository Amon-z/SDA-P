package com.schedule.assistant.backup

import android.content.Context
import androidx.room.withTransaction
import com.schedule.assistant.BuildConfig
import com.schedule.assistant.data.db.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 备份与恢复。
 *
 * 设计要点：
 * - 备份是整个数据集的快照（JSON），带格式版本号，便于将来兼容处理
 * - 恢复在**一个数据库事务**里完成：先清空再写入，失败自动回滚，不会留下"删了一半"的状态
 * - 文件写在应用私有外部目录，不需要任何存储权限；通过 FileProvider 分享/选择
 */
@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true // 兼容更高版本导出的文件
        encodeDefaults = true
    }

    // ---- 供同步模块复用的编解码与数据集读写 ----

    fun encode(payload: BackupPayload): String = json.encodeToString(BackupPayload.serializer(), payload)

    fun decode(text: String): BackupPayload? = runCatching {
        json.decodeFromString(BackupPayload.serializer(), text)
    }.getOrNull()

    /** 当前完整数据集快照 */
    suspend fun buildPayload(): BackupPayload = BackupPayload(
        appVersion = BuildConfig.VERSION_NAME,
        exportedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
        shiftTypes = db.shiftTypeDao().getAll(),
        shifts = db.shiftDao().getAllOnce(),
        alarms = db.alarmDao().getAll(),
        reminderRules = db.reminderRuleDao().getAll(),
        rotationPatterns = db.rotationPatternDao().getAll()
    )

    /** 用给定快照整体替换本地数据（事务内，失败回滚）；返回写入的排班条数 */
    suspend fun applyPayload(payload: BackupPayload): Int {
        db.withTransaction {
            db.shiftDao().deleteAll()
            db.alarmDao().deleteAll()
            db.reminderRuleDao().deleteAll()
            db.rotationPatternDao().deleteAll()
            db.shiftTypeDao().deleteAll()

            if (payload.shiftTypes.isNotEmpty()) db.shiftTypeDao().insertAll(payload.shiftTypes)
            payload.shifts.forEach { db.shiftDao().insert(it) }
            payload.alarms.forEach { db.alarmDao().insert(it) }
            payload.reminderRules.forEach { db.reminderRuleDao().upsert(it) }
            if (payload.rotationPatterns.isNotEmpty()) {
                db.rotationPatternDao().insertAll(payload.rotationPatterns)
            }
        }
        return payload.shifts.size
    }

    private fun exportDir(): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "backups").apply { mkdirs() }

    suspend fun export(): File = withContext(Dispatchers.IO) {
        val payload = buildPayload()
        val file = File(
            exportDir(),
            // 注意：文件名带时分，必须用 LocalDateTime——LocalDate 没有小时字段，格式化会抛异常
            "排班助手备份-${
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
            }.json"
        )
        file.writeText(encode(payload))
        file
    }

    /** 从 JSON 文件恢复；整个过程在一个事务里，失败自动回滚 */
    suspend fun restore(file: File): RestoreResult = withContext(Dispatchers.IO) {
        val payload = try {
            json.decodeFromString(BackupPayload.serializer(), file.readText())
        } catch (e: Exception) {
            return@withContext RestoreResult(false, "文件格式不正确，无法解析")
        }

        if (payload.formatVersion > BackupPayload.CURRENT_FORMAT_VERSION) {
            return@withContext RestoreResult(
                false,
                "备份来自更高版本（v${payload.formatVersion}），请先升级 App"
            )
        }
        if (payload.shiftTypes.isEmpty() && payload.shifts.isEmpty()) {
            return@withContext RestoreResult(false, "备份里没有可恢复的数据")
        }

        try {
            applyPayload(payload)
            RestoreResult(
                success = true,
                message = "已恢复 ${payload.shifts.size} 条排班、${payload.shiftTypes.size} 个班次类型",
                shiftCount = payload.shifts.size
            )
        } catch (e: Exception) {
            RestoreResult(false, "恢复失败，数据已回滚：${e.message}")
        }
    }
}
