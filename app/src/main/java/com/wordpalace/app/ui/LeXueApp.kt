package com.wordpalace.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.wordpalace.app.core.datastore.ThemeMode
import com.wordpalace.app.core.datastore.ThemeState
import com.wordpalace.app.feature.home.HomeScreen
import com.wordpalace.app.feature.knowledge.KnowledgeScreen
import com.wordpalace.app.feature.legacy.openLegacy
import com.wordpalace.app.feature.settings.SettingsScreen
import com.wordpalace.app.feature.study.StudyScreen

/**
 * Compose 主壳：底部四栏导航（首页 / 学习 / 知识库 / 我的）+ NavHost。
 * 英语旧功能通过显式 Intent 打开 MainActivity（Legacy 路由），返回键回到本壳。
 */
@Composable
fun LeXueApp(
    themeState: ThemeState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: LeXueDestination.HOME.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                LeXueDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            if (currentRoute != destination.route) {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(destination.icon, contentDescription = destination.label) },
                        label = { Text(destination.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = LeXueDestination.HOME.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(LeXueDestination.HOME.route) {
                HomeScreen(
                    onOpenLegacy = { openLegacy(context) },
                    onOpenKnowledge = { navController.navigate(LeXueDestination.KNOWLEDGE.route) },
                )
            }
            composable(LeXueDestination.STUDY.route) {
                StudyScreen(onOpenLegacy = { openLegacy(context) })
            }
            composable(LeXueDestination.KNOWLEDGE.route) {
                KnowledgeScreen()
            }
            composable(LeXueDestination.MINE.route) {
                SettingsScreen(
                    themeState = themeState,
                    onThemeModeChange = onThemeModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onOpenLegacy = { openLegacy(context) },
                )
            }
        }
    }
}
