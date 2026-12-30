package com.wordpalace.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.imePadding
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
import com.wordpalace.app.feature.reading.ArticleScreen
import com.wordpalace.app.feature.reading.FeedItemScreen
import com.wordpalace.app.feature.reading.WebReaderScreen
import com.wordpalace.app.feature.backup.BackupScreen
import com.wordpalace.app.feature.path.LessonScreen
import com.wordpalace.app.feature.practice.ListeningScreen
import com.wordpalace.app.feature.mistake.MistakeBookScreen
import com.wordpalace.app.feature.recite.ReciteScreen
import com.wordpalace.app.feature.reading.FeedScreen
import com.wordpalace.app.feature.reading.ReadingScreen
import com.wordpalace.app.feature.review.ReviewSessionScreen
import com.wordpalace.app.feature.settings.SettingsScreen
import com.wordpalace.app.feature.speech.SpeakPracticeScreen
import com.wordpalace.app.feature.study.StudyScreen
import com.wordpalace.app.ui.components.LiquidDock

/**
 * Compose 主壳（2.4）：底部 Dock 五栏（首页 / 学习 / 阅读 / 文库 / 我的）：
 * - 阅读：分级短文 + RSS 订阅（原生化）
 * - 文库：笔记 OCR / AI 整理 / 个人文库（独立一级 Tab，不再是隐藏入口）
 * - 词典：独立页面 dict，从首页快捷入口进入，Dock 仍显示
 * 其余路由：review/{due|new}、books、notebook、word/{word}、spell、speak、ai/settings、ai/sentence、
 *          article/{id}、feed/{name}/{url}、feedItem/{url}/{index}、note/{id}、ocr。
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
    val showBottomBar = currentRoute == ROUTE_DICT || LeXueDestination.entries.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                val dockRoute = if (currentRoute == ROUTE_DICT) "" else currentRoute
                LiquidDock(
                    destinations = LeXueDestination.entries,
                    currentRoute = dockRoute,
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
            modifier = Modifier.padding(innerPadding).imePadding(),
        ) {
            composable(LeXueDestination.HOME.route) {
                HomeScreen(
                    onStartReview = { navController.navigate("review/due") },
                    onStartNew = { navController.navigate("review/new") },
                    onOpenBooks = { navController.navigate("books") },
                    onOpenDict = { navController.navigate(ROUTE_DICT) },
                    onOpenNotebook = { navController.navigate("notebook") },
                    onOpenSpell = { navController.navigate("spell") },
                    onOpenSentence = { navController.navigate("ai/sentence") },
                    onOpenSpeak = { navController.navigate("speak") },
                    onOpenLibrary = { navController.navigate(LeXueDestination.LIBRARY.route) },
                    onOpenOcr = { navController.navigate("ocr") },
                    onOpenLesson = { idx -> navController.navigate("lesson/$idx") },
                    onOpenListening = { navController.navigate("listening") },
                    onOpenMistakes = { navController.navigate("mistakes") },
                    onOpenRecite = { navController.navigate("recite") },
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
                    onOpenLesson = { idx -> navController.navigate("lesson/$idx") },
                    onOpenListening = { navController.navigate("listening") },
                    onOpenMistakes = { navController.navigate("mistakes") },
                    onOpenRecite = { navController.navigate("recite") },
                )
            }
            composable(LeXueDestination.READING.route) {
                ReadingScreen(
                    onOpenArticle = { id -> navController.navigate("article/${Uri.encode(id)}") },
                    onOpenFeed = { name, url -> navController.navigate("feed/${Uri.encode(name)}/${Uri.encode(url)}") },
                )
            }
            composable(LeXueDestination.LIBRARY.route) {
                LibraryScreen(
                    onBack = {},
                    onOpenNote = { id -> navController.navigate("note/${Uri.encode(id)}") },
                    onOpenOcr = { navController.navigate("ocr") },
                    isTab = true,
                )
            }
            composable(LeXueDestination.MINE.route) {
                SettingsScreen(
                    themeState = themeState,
                    onThemeModeChange = onThemeModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onOpenBooks = { navController.navigate("books") },
                    onOpenNotebook = { navController.navigate("notebook") },
                    onOpenAiSettings = { navController.navigate("ai/settings") },
                    onOpenLibrary = { navController.navigate(LeXueDestination.LIBRARY.route) },
                    onOpenOcr = { navController.navigate("ocr") },
                    onOpenBackup = { navController.navigate("backup") },
                )
            }
            composable("backup") {
                BackupScreen(onBack = { navController.popBackStack() })
            }
            composable("listening") { ListeningScreen(onBack = { navController.popBackStack() }) }
            composable("mistakes") { MistakeBookScreen(onBack = { navController.popBackStack() }) }
            composable("recite") { ReciteScreen(onBack = { navController.popBackStack() }) }
            composable(
                route = "lesson/{index}",
                arguments = listOf(navArgument("index") { type = NavType.StringType }),
            ) { entry ->
                val index = entry.arguments?.getString("index")?.toIntOrNull() ?: 0
                LessonScreen(
                    lessonIndex = index,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(ROUTE_DICT) {
                DictScreen(onOpenWord = { word -> navController.navigate("word/${Uri.encode(word)}") })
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
            composable(
                route = "article/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val id = Uri.decode(entry.arguments?.getString("id") ?: "")
                ArticleScreen(
                    articleId = id,
                    onBack = { navController.popBackStack() },
                    onOpenWord = { word -> navController.navigate("word/${Uri.encode(word)}") },
                    onOpenAiSettings = { navController.navigate("ai/settings") },
                )
            }
            composable(
                route = "feed/{name}/{url}",
                arguments = listOf(
                    navArgument("name") { type = NavType.StringType },
                    navArgument("url") { type = NavType.StringType },
                ),
            ) { entry ->
                val name = Uri.decode(entry.arguments?.getString("name") ?: "")
                val url = Uri.decode(entry.arguments?.getString("url") ?: "")
                FeedScreen(
                    name = name,
                    url = url,
                    onBack = { navController.popBackStack() },
                    onOpenItem = { index -> navController.navigate("feedItem/${Uri.encode(url)}/$index") },
                )
            }
            composable(
                route = "feedItem/{url}/{index}",
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType },
                    navArgument("index") { type = NavType.StringType },
                ),
            ) { entry ->
                val url = Uri.decode(entry.arguments?.getString("url") ?: "")
                val index = entry.arguments?.getString("index")?.toIntOrNull() ?: 0
                FeedItemScreen(
                    url = url,
                    index = index,
                    onBack = { navController.popBackStack() },
                    onOpenAiSettings = { navController.navigate("ai/settings") },
                    onOpenReader = { navController.navigate("reader/${Uri.encode(url)}/$index") },
                )
            }
            composable(
                route = "reader/{url}/{index}",
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType },
                    navArgument("index") { type = NavType.StringType },
                ),
            ) { entry ->
                val url = Uri.decode(entry.arguments?.getString("url") ?: "")
                val index = entry.arguments?.getString("index")?.toIntOrNull() ?: 0
                WebReaderScreen(
                    url = url,
                    index = index,
                    onBack = { navController.popBackStack() },
                    onOpenAiSettings = { navController.navigate("ai/settings") },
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