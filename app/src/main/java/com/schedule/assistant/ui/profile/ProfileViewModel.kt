package com.schedule.assistant.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.backup.BackupRepository
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.export.ExportManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val shiftRepository: ShiftRepository,
    private val backupRepository: BackupRepository,
    private val exportManager: ExportManager
) : ViewModel() {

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
