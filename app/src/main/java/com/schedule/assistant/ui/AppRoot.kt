package com.schedule.assistant.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.schedule.assistant.ui.home.HomeScreen
import com.schedule.assistant.ui.profile.ProfileScreen
import com.schedule.assistant.ui.reminder.ReminderScreen
import com.schedule.assistant.ui.shifttype.ShiftTypeScreen
import com.schedule.assistant.ui.stats.StatsScreen
import com.schedule.assistant.ui.theme.ScheduleTheme

/** 底部导航的 5 个目的地 */
private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "日历", Icons.Filled.Home),
    ShiftTypes("shiftTypes", "班次", Icons.Filled.List),
    Reminders("reminder", "提醒", Icons.Filled.Notifications),
    Stats("stats", "统计", Icons.Filled.DateRange),
    Profile("profile", "我的", Icons.Filled.Person)
}

@Composable
fun AppRoot(viewModel: RootViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    ScheduleTheme(themeMode = settings.themeMode) {
        // 首次启动引导：把通知/精确闹钟/后台运行三件事一次说清
        if (!settings.guideShown) {
            FirstRunGuideDialog(onDismiss = viewModel::markGuideShown)
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination

        Scaffold(
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Tab.Home.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(Tab.Home.route) { HomeScreen() }
                composable(Tab.ShiftTypes.route) { ShiftTypeScreen() }
                composable(Tab.Reminders.route) { ReminderScreen() }
                composable(Tab.Stats.route) { StatsScreen() }
                composable(Tab.Profile.route) {
                    ProfileScreen(
                        settings = settings,
                        onThemeChange = viewModel::setThemeMode
                    )
                }
            }
        }
    }
}
