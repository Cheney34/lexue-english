package com.wordpalace.app.feature.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.BuildConfig
import com.wordpalace.app.core.datastore.ThemeMode
import com.wordpalace.app.core.datastore.ThemeState
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/** 「我的」页（2.0 原生版）：外观（主题）、学习设置（词书 / 每日新词 / 自动发音）、关于 */
@Composable
fun SettingsScreen(
    themeState: ThemeState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onOpenBooks: () -> Unit,
    onOpenNotebook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val study by StudyStore.settings.collectAsStateWithLifecycle()
    val books by StudyStore.books.collectAsStateWithLifecycle()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val bookName = books.firstOrNull { it.id == study.bookId }?.name ?: study.bookId

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.lg, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Text(text = "我的", style = MaterialTheme.typography.headlineMedium)

        // ---------- 外观 ----------
        SectionCard(title = "外观") {
            Text(text = "主题模式", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = ThemeMode.entries
                modes.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = themeState.mode == mode,
                        onClick = { onThemeModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        icon = {},
                        label = { Text(mode.label()) },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "动态取色", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = if (dynamicSupported) {
                            "Android 12+ 跟随壁纸取色；关闭后使用乐学品牌蓝"
                        } else {
                            "需要 Android 12 及以上；本机使用乐学品牌蓝"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = dynamicSupported && themeState.dynamicColor,
                    onCheckedChange = onDynamicColorChange,
                    enabled = dynamicSupported,
                )
            }
        }

        // ---------- 学习 ----------
        SectionCard(title = "学习") {
            SettingsRow(
                title = "当前词书",
                subtitle = if (ready) "$bookName · 点这里切换" else "加载中…",
                onClick = onOpenBooks,
            )
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "每日新词", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "每次最多创建 ${study.dailyNew} 张新卡",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { scope.launch { StudyStore.setDailyNew(study.dailyNew - 5) } },
                    enabled = study.dailyNew > 5,
                ) { Text("−") }
                Text(text = "${study.dailyNew}", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = { scope.launch { StudyStore.setDailyNew(study.dailyNew + 5) } },
                    enabled = study.dailyNew < 100,
                ) { Text("+") }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "翻卡自动发音", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "翻面时自动朗读单词（使用系统 TTS 引擎）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = study.autoSpeak,
                    onCheckedChange = { enabled -> scope.launch { StudyStore.setAutoSpeak(enabled) } },
                )
            }
            HorizontalDivider()
            SettingsRow(
                title = "生词本",
                subtitle = "共 ${cards.size} 个单词，可筛选 / 朗读 / 删除",
                onClick = onOpenNotebook,
            )
            HorizontalDivider()
            SettingsRow(title = "数据备份与恢复", subtitle = "后续版本提供", enabled = false)
        }

        // ---------- 关于 ----------
        SectionCard(title = "关于") {
            InfoRow("应用", "乐学（基于 lexue-english 渐进重制）")
            InfoRow("版本", "${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）")
            InfoRow("主壳", "Gradle · Kotlin · Jetpack Compose")
            InfoRow("旧版基线", "lexue-english v1.3.1")
        }
    }
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "跟随系统"
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.DARK -> "深色"
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val spacing = LocalLeXueSpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (enabled && onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val spacing = LocalLeXueSpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.xxs),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = spacing.md),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
    }
}
