package com.wordpalace.app.ui.preview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.wordpalace.app.core.datastore.ThemeMode
import com.wordpalace.app.core.datastore.ThemeState
import com.wordpalace.app.core.design.LeXueTheme
import com.wordpalace.app.feature.dict.DictScreen
import com.wordpalace.app.feature.home.HomeScreen
import com.wordpalace.app.feature.settings.SettingsScreen
import com.wordpalace.app.feature.study.StudyScreen

// 设计系统 / 页面预览：供 Android CLI `android preview render` 在无设备环境下渲染校验
private val previewThemeState = ThemeState(mode = ThemeMode.SYSTEM, dynamicColor = false)

@Preview(name = "Home · Light", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun HomePreviewLight() {
    LeXueTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            HomeScreen(
                onStartReview = {},
                onStartNew = {},
                onOpenBooks = {},
                onOpenDict = {},
                onOpenNotebook = {},
                onOpenSpell = {},
                onOpenSentence = {},
                onOpenSpeak = {},
            )
        }
    }
}

@Preview(name = "Home · Dark", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun HomePreviewDark() {
    LeXueTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            HomeScreen(
                onStartReview = {},
                onStartNew = {},
                onOpenBooks = {},
                onOpenDict = {},
                onOpenNotebook = {},
                onOpenSpell = {},
                onOpenSentence = {},
                onOpenSpeak = {},
            )
        }
    }
}

@Preview(name = "Study · Light", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun StudyPreviewLight() {
    LeXueTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            StudyScreen(
                onStartReview = {},
                onStartNew = {},
                onOpenBooks = {},
                onOpenNotebook = {},
            )
        }
    }
}

@Preview(name = "Dict · Light", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun DictPreviewLight() {
    LeXueTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            DictScreen(onOpenWord = {})
        }
    }
}

@Preview(name = "Settings · Light", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun SettingsPreviewLight() {
    LeXueTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            SettingsScreen(
                themeState = previewThemeState,
                onThemeModeChange = {},
                onDynamicColorChange = {},
                onOpenBooks = {},
                onOpenNotebook = {},
            )
        }
    }
}

@Preview(name = "Settings · Dark", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun SettingsPreviewDark() {
    LeXueTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
        Surface(modifier = Modifier.fillMaxSize()) {
            SettingsScreen(
                themeState = previewThemeState,
                onThemeModeChange = {},
                onDynamicColorChange = {},
                onOpenBooks = {},
                onOpenNotebook = {},
            )
        }
    }
}
