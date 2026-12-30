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
import com.wordpalace.app.ui.LeXueApp
import kotlinx.coroutines.launch

/**
 * Phase 1：Compose 主壳入口（原 MainActivity 作为 Legacy WebView 路由保留，不再是 LAUNCHER）。
 * 这里只做一件事：读主题设置 → 套主题 → 进 [LeXueApp]。
 */
class LeXueActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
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
