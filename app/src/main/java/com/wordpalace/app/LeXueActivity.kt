package com.wordpalace.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.datastore.ThemePreferences
import com.wordpalace.app.core.datastore.ThemeState
import com.wordpalace.app.core.design.LeXueTheme
import com.wordpalace.app.core.gamify.GamifyStore
import com.wordpalace.app.core.library.LibraryStore
import com.wordpalace.app.core.reading.ReadingStore
import com.wordpalace.app.core.backup.WebDavStore
import com.wordpalace.app.core.study.PathStore
import com.wordpalace.app.core.mistake.MistakeStore
import com.wordpalace.app.core.reminder.ReminderStore
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.speech.SpeechEngineStore
import com.wordpalace.app.core.speech.TtsEngineStore
import com.wordpalace.app.core.study.LegacyMigration
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.LeXueApp
import com.wordpalace.app.widget.LeXueWidgetProvider
import kotlinx.coroutines.launch

/**
 * 应用入口（2.1）：
 * 初始化学习仓库 / 打卡积分 / AI 配置 / 学习提醒 → 尝试一次性迁移 1.x 旧数据 → 套主题 → 进 [LeXueApp]。
 * 旧版 WebView 的 MainActivity 已不再作为任何页面入口。
 */
class LeXueActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        GamifyStore.init(applicationContext)
        AiConfigStore.init(applicationContext)
        SpeechEngineStore.init(applicationContext)
        TtsEngineStore.init(applicationContext)
        FeedbackSounds.init(applicationContext)
        LibraryStore.init(applicationContext)
        ReadingStore.init(applicationContext)
        WebDavStore.init(applicationContext)
        PathStore.init(applicationContext)
        MistakeStore.init(applicationContext)
        ReminderStore.init(applicationContext)
        StudyStore.init(applicationContext)
        ReminderStore.apply(applicationContext)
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

    override fun onResume() {
        super.onResume()
        // 回到前台时刷新桌面小组件（今日复习 / 打卡 / XP 可能已变化）
        LeXueWidgetProvider.refresh(applicationContext)
    }
}