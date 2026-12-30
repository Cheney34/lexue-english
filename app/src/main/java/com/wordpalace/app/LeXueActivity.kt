package com.wordpalace.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.datastore.ThemePreferences
import com.wordpalace.app.core.datastore.ThemeState
import com.wordpalace.app.core.design.LeXueTheme
import com.wordpalace.app.core.study.LegacyMigration
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.LeXueApp
import kotlinx.coroutines.launch

/**
 * 应用入口（2.0）：初始化学习仓库 → 尝试一次性迁移 1.x 旧数据 → 套主题 → 进 [LeXueApp]。
 * 旧版 WebView 的 MainActivity 已不再作为任何页面入口。
 */
class LeXueActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        StudyStore.init(applicationContext)
        LegacyMigration.runIfNeeded(this)
        setContent {
            val prefs = remember { ThemePreferences(applicationContext) }
            val scope = rememberCoroutineScope()
            val themeState by prefs.state.collectAsStateWithLifecycle(initialValue = ThemeState())
            LeXueTheme(themeMode = themeState.mode, dynamicColor = themeState.dynamicColor) {
                LeXueApp(
                    themeState = themeState,
                    onThemeModeChange = { mode -> scope.launch { prefs.setMode(mode) } },
                    onDynamicColorChange = { enabled -> scope.launch { prefs.setDynamicColor(enabled) } },
                )
            }
        }
    }
}
