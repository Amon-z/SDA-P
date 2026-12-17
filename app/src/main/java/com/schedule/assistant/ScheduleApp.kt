package com.schedule.assistant

import android.app.Application
import android.content.res.Configuration as AndroidConfiguration
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.data.repository.RotationPatternRepository
import com.schedule.assistant.service.ReminderCoordinator
import com.schedule.assistant.widget.WeeklyScheduleWidgetUpdater
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CancellationException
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

    private var lastNightMode: Int = AndroidConfiguration.UI_MODE_NIGHT_UNDEFINED

    override fun onCreate() {
        super.onCreate()
        lastNightMode = resources.configuration.uiMode and AndroidConfiguration.UI_MODE_NIGHT_MASK
        // 首次启动写入内置班次类型（早班 / 夜班 / 休息）与班制预设
        appScope.launch {
            shiftTypeRepository.ensureDefaults()
            rotationPatternRepository.ensurePresets()
        }
        // 启动提醒闭环：班表或规则一变，系统闹钟自动重排
        reminderCoordinator.start(appScope)
        // 排班、班次类型或应用内主题变化后，自动刷新桌面上的本周排班小组件
        widgetUpdater.start(appScope)
    }

    override fun onConfigurationChanged(newConfig: AndroidConfiguration) {
        super.onConfigurationChanged(newConfig)
        val nightMode = newConfig.uiMode and AndroidConfiguration.UI_MODE_NIGHT_MASK
        if (nightMode == lastNightMode) return
        lastNightMode = nightMode

        // 系统深浅色切换时进程通常仍存活；立即刷新小组件，避免等待 30 分钟周期更新。
        if (!::widgetUpdater.isInitialized) return
        appScope.launch {
            try {
                widgetUpdater.updateAll()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "深浅色模式切换后刷新本周排班小组件失败", error)
            }
        }
    }

    private companion object {
        const val TAG = "ScheduleApp"
    }
}
