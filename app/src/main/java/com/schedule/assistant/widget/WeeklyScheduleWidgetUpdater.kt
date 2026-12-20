package com.schedule.assistant.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.schedule.assistant.core.toKey
import com.schedule.assistant.data.prefs.SettingsRepository
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Hilt EntryPoint：供 AppWidgetProvider 等系统组件读取应用依赖。 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun weeklyScheduleWidgetUpdater(): WeeklyScheduleWidgetUpdater
}

/**
 * 滚动七天排班小组件的刷新协调器。
 *
 * 观察排班、班次类型与主题设置 Flow，任何增删改、周期铺排、清除、备份恢复、同步落库
 * 或深浅色设置变化后都会刷新；另外由 AppWidgetProvider 在添加/缩放/30 分钟周期更新时触发。
 */
@Singleton
class WeeklyScheduleWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val shiftRepository: ShiftRepository,
    private val shiftTypeRepository: ShiftTypeRepository,
    private val settingsRepository: SettingsRepository
) {
    private val providerComponent = ComponentName(context, WeeklyScheduleWidgetProvider::class.java)

    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(
                shiftRepository.observeAll(),
                shiftTypeRepository.observeAll(),
                settingsRepository.settings.map { it.themeMode }.distinctUntilChanged()
            ) { _, _, _ -> Unit }
                .conflate()
                .collect {
                    try {
                        updateAll()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        // 单次刷新失败不能让观察协程永久退出，否则后续排班变化将不再刷新。
                        Log.w(TAG, "刷新七天排班小组件失败", error)
                    }
                }
        }
    }

    suspend fun updateAll(optionOverrides: Map<Int, Bundle> = emptyMap()) {
        val manager = AppWidgetManager.getInstance(context)
        val widgetIds = manager.getAppWidgetIds(providerComponent)
        if (widgetIds.isEmpty()) return

        val today = LocalDate.now()
        val (rangeStart, rangeEnd) = WeeklyScheduleBuilder.displayRange(today)
        val rangeShifts = shiftRepository.getBetween(rangeStart.toKey(), rangeEnd.toKey())
        val types = shiftTypeRepository.getAll()
        val model = WeeklyScheduleBuilder.build(today, rangeShifts, types)
        val themeMode = settingsRepository.settings.first().themeMode
        val theme = resolveWeeklyWidgetTheme(context, themeMode)
        val viewsByLayout = mutableMapOf<WeeklyWidgetLayout, RemoteViews>()
        widgetIds.forEach { widgetId ->
            val options = optionOverrides[widgetId] ?: manager.getAppWidgetOptions(widgetId)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val layout = selectWeeklyWidgetLayout(minHeightDp)
            val views = viewsByLayout.getOrPut(layout) {
                WeeklyScheduleWidgetRenderer.build(context, model, layout, theme)
            }
            manager.updateAppWidget(widgetId, views)
        }
    }

    private companion object {
        const val TAG = "WeeklyScheduleWidget"
    }
}
