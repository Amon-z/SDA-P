package com.schedule.assistant

import android.app.Application
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.service.ReminderCoordinator
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ScheduleApp : Application() {

    @Inject
    lateinit var shiftTypeRepository: ShiftTypeRepository

    @Inject
    lateinit var reminderCoordinator: ReminderCoordinator

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 首次启动写入内置班次类型（早班 / 夜班 / 休息）
        appScope.launch { shiftTypeRepository.ensureDefaults() }
        // 启动提醒闭环：班表或规则一变，系统闹钟自动重排
        reminderCoordinator.start(appScope)
    }
}
