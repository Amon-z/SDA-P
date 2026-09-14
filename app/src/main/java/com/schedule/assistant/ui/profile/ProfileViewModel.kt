package com.schedule.assistant.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.backup.BackupRepository
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.export.ExportManager
import com.schedule.assistant.sync.SyncRepository
import com.schedule.assistant.sync.SyncSettings
import com.schedule.assistant.sync.SyncSettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val shiftRepository: ShiftRepository,
    private val backupRepository: BackupRepository,
    private val exportManager: ExportManager,
    private val syncRepository: SyncRepository,
    syncSettingsStore: SyncSettingsStore
) : ViewModel() {

    val syncSettings: StateFlow<SyncSettings> = syncSettingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncSettings())

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    fun saveSyncSettings(
        enabled: Boolean,
        serverUrl: String,
        username: String,
        password: String,
        remotePath: String,
        autoSync: Boolean
    ) = viewModelScope.launch {
        syncRepository.saveSettings(enabled, serverUrl, username, password, remotePath, autoSync)
        _syncMessage.value = "配置已保存"
    }

    fun testSyncConnection() = viewModelScope.launch {
        _syncMessage.value = "正在测试连接…"
        _syncMessage.value = syncRepository.testConnection()
    }

    fun syncNow() = viewModelScope.launch {
        _syncMessage.value = "正在同步…"
        _syncMessage.value = syncRepository.syncNow()
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun clearAllShifts() = viewModelScope.launch { shiftRepository.clearAll() }

    /** 操作结果提示（备份导出位置 / 恢复结果） */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun exportBackup() = viewModelScope.launch {
        runCatching {
            val file = backupRepository.export()
            val shared = exportManager.share(file, "application/json")
            _message.value = if (shared) "已导出 ${file.name}"
            else "已备份到 ${file.parentFile?.name}/${file.name}（设备上没有可分享的应用）"
        }.onFailure { _message.value = "备份失败：${it.message}" }
    }

    fun restoreBackup(file: File) = viewModelScope.launch {
        val result = backupRepository.restore(file)
        _message.value = result.message
    }

    fun clearMessage() {
        _message.value = null
    }
}
