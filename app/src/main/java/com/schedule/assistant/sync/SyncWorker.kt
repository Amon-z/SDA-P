package com.schedule.assistant.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** 定时自动同步（每 6 小时一次，仅在用户开启自动同步时排入） */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val syncRepository: SyncRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = runCatching {
        val message = syncRepository.syncNow()
        when {
            message.startsWith("同步完成") -> Result.success()
            // 配置没开或没填：不是可重试的失败，直接结束，避免无限退避重试
            message.startsWith("同步未启用") || message.startsWith("请先填写") -> Result.success()
            else -> Result.retry()
        }
    }.getOrElse { Result.retry() }

    companion object {
        const val WORK_NAME = "scheduling-assistant-sync"
    }
}
