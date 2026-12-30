package com.wordpalace.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wordpalace.app.core.datastore.ThemeMode
import com.wordpalace.app.core.datastore.ThemeState
import com.wordpalace.app.feature.books.BooksScreen
import com.wordpalace.app.feature.dict.DictScreen
import com.wordpalace.app.feature.dict.WordDetailScreen
import com.wordpalace.app.feature.home.HomeScreen
import com.wordpalace.app.feature.notebook.NotebookScreen
import com.wordpalace.app.feature.review.ReviewSessionScreen
import com.wordpalace.app.feature.settings.SettingsScreen
import com.wordpalace.app.feature.study.StudyScreen

/**
 * Compose 主壳（2.0 原生版）：底部四栏（首页 / 学习 / 词典 / 我的） + NavHost。
 * 旧版 WebView 路由已移除：背单词、词书、词典、生词本全部原生实现。
 */
@Composable
fun LeXueApp(
    themeState: ThemeState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: LeXueDestination.HOME.route
    val showBottomBar = LeXueDestination.entries.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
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
                    onStartReview = { navController.navigate("review/due") },
                    onStartNew = { navController.navigate("review/new") },
                    onOpenBooks = { navController.navigate("books") },
                    onOpenDict = { navController.navigate(LeXueDestination.DICT.route) },
                    onOpenNotebook = { navController.navigate("notebook") },
                )
            }
            composable(LeXueDestination.STUDY.route) {
                StudyScreen(
                    onStartReview = { navController.navigate("review/due") },
                    onStartNew = { navController.navigate("review/new") },
                    onOpenBooks = { navController.navigate("books") },
                    onOpenNotebook = { navController.navigate("notebook") },
                )
            }
            composable(LeXueDestination.DICT.route) {
                DictScreen(onOpenWord = { word -> navController.navigate("word/${Uri.encode(word)}") })
            }
            composable(LeXueDestination.MINE.route) {
                SettingsScreen(
                    themeState = themeState,
                    onThemeModeChange = onThemeModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onOpenBooks = { navController.navigate("books") },
                    onOpenNotebook = { navController.navigate("notebook") },
                )
            }
            composable("review/{mode}") { entry ->
                val mode = entry.arguments?.getString("mode") ?: "due"
                ReviewSessionScreen(
                    mode = mode,
                    onExit = { navController.popBackStack() },
                )
            }
            composable("books") {
                BooksScreen(onBack = { navController.popBackStack() })
            }
            composable("notebook") {
                NotebookScreen(
                    onBack = { navController.popBackStack() },
                    onOpenWord = { word -> navController.navigate("word/${Uri.encode(word)}") },
                )
            }
            composable(
                route = "word/{word}",
                arguments = listOf(navArgument("word") { type = NavType.StringType }),
            ) { entry ->
                val word = Uri.decode(entry.arguments?.getString("word") ?: "")
                WordDetailScreen(word = word, onBack = { navController.popBackStack() })
            }
        }
    }
}
