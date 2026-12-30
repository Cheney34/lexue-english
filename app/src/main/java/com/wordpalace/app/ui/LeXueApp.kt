package com.wordpalace.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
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
import com.wordpalace.app.feature.ai.AiSentenceScreen
import com.wordpalace.app.feature.ai.AiSettingsScreen
import com.wordpalace.app.feature.books.BooksScreen
import com.wordpalace.app.feature.dict.DictScreen
import com.wordpalace.app.feature.dict.WordDetailScreen
import com.wordpalace.app.feature.home.HomeScreen
import com.wordpalace.app.feature.library.LibraryScreen
import com.wordpalace.app.feature.library.NoteDetailScreen
import com.wordpalace.app.feature.library.OcrScreen
import com.wordpalace.app.feature.notebook.NotebookScreen
import com.wordpalace.app.feature.practice.SpellScreen
import com.wordpalace.app.feature.review.ReviewSessionScreen
import com.wordpalace.app.feature.settings.SettingsScreen
import com.wordpalace.app.feature.speech.SpeakPracticeScreen
import com.wordpalace.app.feature.study.StudyScreen
import com.wordpalace.app.ui.components.LiquidDock

/**
 * Compose 主壳（2.1）：底部四栏（首页 / 学习 / 词典 / 我的）使用 LiquidDock 玻璃拟态悬浮导航 + NavHost。
 * 路由：review/{due|new}、books、notebook、word/{word}、spell、speak、ai/settings、ai/sentence。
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
                LiquidDock(
                    destinations = LeXueDestination.entries,
                    currentRoute = currentRoute,
                    onSelect = { destination ->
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
                )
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
                    onOpenSpell = { navController.navigate("spell") },
                    onOpenSentence = { navController.navigate("ai/sentence") },
                    onOpenSpeak = { navController.navigate("speak") },
                    onOpenLibrary = { navController.navigate("library") },
                    onOpenOcr = { navController.navigate("ocr") },
                )
            }
            composable(LeXueDestination.STUDY.route) {
                StudyScreen(
                    onStartReview = { navController.navigate("review/due") },
                    onStartNew = { navController.navigate("review/new") },
                    onOpenBooks = { navController.navigate("books") },
                    onOpenNotebook = { navController.navigate("notebook") },
                    onOpenSpell = { navController.navigate("spell") },
                    onOpenSpeak = { navController.navigate("speak") },
                    onOpenSentence = { navController.navigate("ai/sentence") },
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
                    onOpenAiSettings = { navController.navigate("ai/settings") },
                    onOpenLibrary = { navController.navigate("library") },
                    onOpenOcr = { navController.navigate("ocr") },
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
                WordDetailScreen(
                    word = word,
                    onBack = { navController.popBackStack() },
                    onOpenAiSettings = { navController.navigate("ai/settings") },
                )
            }
            composable("spell") {
                SpellScreen(onBack = { navController.popBackStack() })
            }
            composable("speak") {
                SpeakPracticeScreen(onBack = { navController.popBackStack() })
            }
            composable("ai/settings") {
                AiSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable("ai/sentence") {
                AiSentenceScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAiSettings = { navController.navigate("ai/settings") },
                )
            }
            composable("library") {
                LibraryScreen(
                    onBack = { navController.popBackStack() },
                    onOpenNote = { id -> navController.navigate("note/${Uri.encode(id)}") },
                    onOpenOcr = { navController.navigate("ocr") },
                )
            }
            composable(
                route = "note/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val id = Uri.decode(entry.arguments?.getString("id") ?: "")
                NoteDetailScreen(
                    noteId = id,
                    onBack = { navController.popBackStack() },
                    onOpenAiSettings = { navController.navigate("ai/settings") },
                )
            }
            composable("ocr") {
                OcrScreen(
                    onBack = { navController.popBackStack() },
                    onOpenNote = { id ->
                        navController.navigate("note/${Uri.encode(id)}") {
                            popUpTo("ocr") { inclusive = true }
                        }
                    },
                    onOpenAiSettings = { navController.navigate("ai/settings") },
                )
            }
        }
    }
}