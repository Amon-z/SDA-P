package com.schedule.assistant

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.data.repository.RotationPatternRepository
import com.schedule.assistant.service.ReminderCoordinator
import com.schedule.assistant.widget.WeeklyScheduleWidgetUpdater
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ScheduleApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    /** 让 WorkManager 用 Hilt 创建 Worker（自动同步用） */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()


    @Inject
    lateinit var shiftTypeRepository: ShiftTypeRepository

    @Inject
    lateinit var reminderCoordinator: ReminderCoordinator

    @Inject
    lateinit var rotationPatternRepository: RotationPatternRepository

    @Inject
    lateinit var widgetUpdater: WeeklyScheduleWidgetUpdater

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 首次启动写入内置班次类型（早班 / 夜班 / 休息）与班制预设
        appScope.launch {
            shiftTypeRepository.ensureDefaults()
            rotationPatternRepository.ensurePresets()
        }
        // 启动提醒闭环：班表或规则一变，系统闹钟自动重排
        reminderCoordinator.start(appScope)
        // 排班或班次类型变化后，自动刷新桌面上的本周排班小组件
        widgetUpdater.start(appScope)
    }
}
