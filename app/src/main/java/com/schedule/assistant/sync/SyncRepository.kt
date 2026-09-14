package com.schedule.assistant.sync

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.schedule.assistant.backup.BackupRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 同步编排：本地为真源，远端只是副本。
 *
 * 流程：读取本地快照 → 下载远端 → 与"上次同步基线"做三方合并
 * → 把合并结果写回本地（事务）→ 上传远端 → 保存新的基线。
 */
@Singleton
class SyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupRepository: BackupRepository,
    private val webDav: WebDavClient,
    private val store: SyncSettingsStore
) {
    private fun baseFile() = File(context.filesDir, "sync-base.json")

    private fun remoteUrl(settings: SyncSettings): String {
        val base = settings.serverUrl.trim().trimEnd('/')
        val path = settings.remotePath.trim().trimStart('/')
        return "$base/$path"
    }

    suspend fun testConnection(): String {
        val s = store.current()
        return when (val r = webDav.testConnection(s.serverUrl, s.username, s.password)) {
            is DavResult.Ok -> r.value
            is DavResult.Failure -> r.message
        }
    }

    /** 立即同步一次；返回给用户看的消息 */
    suspend fun syncNow(): String {
        val settings = store.current()
        if (!settings.enabled) return "同步未启用"
        if (settings.serverUrl.isBlank()) return "请先填写服务器地址"

        val url = remoteUrl(settings)
        val local = backupRepository.buildPayload()

        val remoteBytes = when (val r = webDav.download(url, settings.username, settings.password)) {
            is DavResult.Failure -> return finishWith(r.message)
            is DavResult.Ok -> r.value
        }
        val remote = remoteBytes?.toString(Charsets.UTF_8)?.let { backupRepository.decode(it) }
        val base = baseFile().takeIf { it.exists() }?.readText()?.let { backupRepository.decode(it) }

        val merged = SyncMerger.merge(local, remote, base)
        backupRepository.applyPayload(merged.payload)

        val uploadResult = webDav.upload(
            url, settings.username, settings.password,
            backupRepository.encode(merged.payload).toByteArray(Charsets.UTF_8)
        )
        if (uploadResult is DavResult.Failure) return finishWith(uploadResult.message)

        baseFile().writeText(backupRepository.encode(merged.payload))

        val stats = merged.stats
        val message = buildString {
            append("同步完成")
            val parts = buildList {
                if (stats.addedFromRemote > 0) add("从远端合入 ${stats.addedFromRemote} 项")
                if (stats.keptRemoteChanges > 0) add("采用远端改动 ${stats.keptRemoteChanges} 项")
                if (stats.keptLocalChanges > 0) add("上本机改动 ${stats.keptLocalChanges} 项")
                if (stats.conflicts > 0) add("冲突 ${stats.conflicts} 处")
                if (stats.deletedLocal > 0) add("删除 ${stats.deletedLocal} 项")
                if (stats.deletedRemote > 0) add("同步删除 ${stats.deletedRemote} 项")
            }
            if (parts.isEmpty()) append("：已是最新") else append("：").append(parts.joinToString("，"))
        }
        return finishWith(message)
    }

    private suspend fun finishWith(message: String): String {
        store.recordResult(message)
        return message
    }

    /** 保存配置，并按需开启/关闭定时自动同步 */
    suspend fun saveSettings(
        enabled: Boolean,
        serverUrl: String,
        username: String,
        password: String,
        remotePath: String,
        autoSyncEnabled: Boolean
    ) {
        store.save(enabled, serverUrl, username, password, remotePath, autoSyncEnabled)
        scheduleAutoSync(enabled && autoSyncEnabled)
    }

    private fun scheduleAutoSync(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (enabled) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).build()
            workManager.enqueueUniquePeriodicWork(
                SyncWorker.WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request
            )
        } else {
            workManager.cancelUniqueWork(SyncWorker.WORK_NAME)
        }
    }
}
