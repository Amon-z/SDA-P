package com.schedule.assistant.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.schedule.assistant.data.prefs.AppSettings
import com.schedule.assistant.ui.home.HomeScreen
import com.schedule.assistant.ui.profile.ProfileScreen
import com.schedule.assistant.ui.reminder.ReminderScreen
import com.schedule.assistant.ui.shifttype.ShiftTypeScreen
import com.schedule.assistant.ui.stats.StatsScreen
import com.schedule.assistant.ui.theme.ScheduleTheme

/** 底部导航的 5 个目的地 */
internal enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "日历", Icons.Filled.Home),
    ShiftTypes("shiftTypes", "班次", Icons.Filled.List),
    Reminders("reminder", "提醒", Icons.Filled.Notifications),
    Stats("stats", "统计", Icons.Filled.DateRange),
    Profile("profile", "我的", Icons.Filled.Person)
}

/** 按用户设置过滤底栏；「我的」永远保留，不能隐藏。 */
internal fun visibleTabs(settings: AppSettings): List<Tab> = Tab.entries.filter { tab ->
    when (tab) {
        Tab.Home -> settings.showCalendarTab
        Tab.ShiftTypes -> settings.showShiftTypesTab
        Tab.Reminders -> settings.showRemindersTab
        Tab.Stats -> settings.showStatsTab
        Tab.Profile -> true
    }
}

@Composable
fun AppRoot(viewModel: RootViewModel = hiltViewModel()) {
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()

    ScheduleTheme(
        themeMode = settingsState?.themeMode ?: 0,
        dynamicColor = settingsState?.dynamicColorEnabled ?: false
    ) {
        // DataStore 读取完成后再决定初始页，避免隐藏「日历」后仍先闪到日历页
        val settings = settingsState
        if (settings != null) {
            AppContent(settings = settings, viewModel = viewModel)
        }
    }
}

@Composable
private fun AppContent(
    settings: AppSettings,
    viewModel: RootViewModel
) {
    // 首次启动引导：把通知/精确闹钟/后台运行三件事一次说清
    if (!settings.guideShown) {
        FirstRunGuideDialog(onDismiss = viewModel::markGuideShown)
    }

    val tabs = visibleTabs(settings)
    val firstVisibleTab = tabs.first() // Profile 永远存在，因此列表不会为空
    var selectedRoute by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedTab = tabs.firstOrNull { it.route == selectedRoute } ?: firstVisibleTab

    // 如果保存的页面已经被隐藏，立刻回退到当前第一个可见页
    LaunchedEffect(selectedTab.route) {
        if (selectedRoute != selectedTab.route) {
            selectedRoute = selectedTab.route
        }
    }

    // 返回键只回到当前第一个可见页，绝不回到已隐藏页面
    BackHandler(enabled = selectedTab != firstVisibleTab) {
        selectedRoute = firstVisibleTab.route
    }

    val stateHolder = rememberSaveableStateHolder()

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedRoute = tab.route },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            stateHolder.SaveableStateProvider(selectedTab.route) {
                when (selectedTab) {
                    Tab.Home -> HomeScreen()
                    Tab.ShiftTypes -> ShiftTypeScreen()
                    Tab.Reminders -> ReminderScreen()
                    Tab.Stats -> StatsScreen()
                    Tab.Profile -> ProfileScreen(
                        settings = settings,
                        onThemeChange = viewModel::setThemeMode,
                        onDynamicColorChange = viewModel::setDynamicColorEnabled,
                        onShowCalendarTabChange = viewModel::setShowCalendarTab,
                        onShowShiftTypesTabChange = viewModel::setShowShiftTypesTab,
                        onShowRemindersTabChange = viewModel::setShowRemindersTab,
                        onShowStatsTabChange = viewModel::setShowStatsTab
                    )
                }
            }
        }
    }
}
