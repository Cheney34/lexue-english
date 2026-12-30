package com.wordpalace.app.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.BuildConfig
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.datastore.ThemeMode
import com.wordpalace.app.core.datastore.ThemeState
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.gamify.GamifyLogic
import com.wordpalace.app.core.gamify.GamifyStore
import com.wordpalace.app.core.reminder.ReminderSettings
import com.wordpalace.app.core.reminder.ReminderStore
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.speech.SpeechEngine
import com.wordpalace.app.core.speech.SpeechEngineStore
import com.wordpalace.app.core.speech.TtsEngine
import com.wordpalace.app.core.speech.TtsEngineStore
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.DailyLogic
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 「我的」页（2.1）：外观（主题）、学习设置（词书 / 每日新词 / 自动发音 / 生词本）、
 * AI 接口（个人 API）、学习提醒（每日本地通知）、关于。
 */
@Composable
fun SettingsScreen(
    themeState: ThemeState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onOpenBooks: () -> Unit,
    onOpenNotebook: () -> Unit,
    onOpenAiSettings: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenOcr: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val study by StudyStore.settings.collectAsStateWithLifecycle()
    val books by StudyStore.books.collectAsStateWithLifecycle()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val aiConfig by AiConfigStore.config.collectAsStateWithLifecycle()
    val reminder by ReminderStore.settings.collectAsStateWithLifecycle()
    val gamify by GamifyStore.state.collectAsStateWithLifecycle()
    val speechEngine by SpeechEngineStore.state.collectAsStateWithLifecycle()
    val ttsEngine by TtsEngineStore.state.collectAsStateWithLifecycle()
    val soundEnabled by FeedbackSounds.enabled.collectAsStateWithLifecycle()
    val speaker = rememberSpeaker()
    val scope = rememberCoroutineScope()
    val bookName = books.firstOrNull { it.id == study.bookId }?.name ?: study.bookId

    val todayKey = DailyLogic.dayKey()
    val todayXp = GamifyLogic.todayXp(gamify, todayKey)
    val level = GamifyLogic.levelFor(gamify.totalXp)

    var showTimeDialog by remember { mutableStateOf(false) }
    var hourText by remember { mutableStateOf("") }
    var minuteText by remember { mutableStateOf("") }
    var reminderNotice by remember { mutableStateOf<String?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            ReminderStore.update(context, ReminderStore.settings.value.copy(enabled = true))
            reminderNotice = null
        } else {
            reminderNotice = "未授予通知权限，提醒无法显示；可到系统设置里为乐学开启通知。"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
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
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "答题音效", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "答对「叮」、答错提示音；复习评分、拼写练习、跟读评测都会响",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = soundEnabled,
                    onCheckedChange = { FeedbackSounds.setEnabled(it) },
                )
            }
            HorizontalDivider()
            SettingsRow(
                title = "生词本",
                subtitle = "共 ${cards.size} 个单词，可筛选 / 朗读 / 删除",
                onClick = onOpenNotebook,
            )
            HorizontalDivider()
            SettingsRow(
                title = "打卡积分",
                subtitle = "Lv.$level · 累计 ${gamify.totalXp} XP · 今日 +$todayXp XP（目标 ${gamify.goalXp} XP）",
            )
        }

        // ---------- AI ----------
        SectionCard(title = "AI（个人 API）") {
            SettingsRow(
                title = "AI 接口设置",
                subtitle = if (aiConfig.isConfigured) {
                    "已配置 · ${AiConfigStore.maskKey(aiConfig.apiKey)} · ${aiConfig.model} · 点此修改"
                } else {
                    "未配置 · 点此接入你自己的 OpenAI 兼容 API（最高优先级功能）"
                },
                onClick = onOpenAiSettings,
            )
            Text(
                text = "用于：单词 AI 扩展讲解、AI 造句批改。API Key 只存本机私有存储，不写日志、不进备份。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---------- 语音识别引擎 ----------
        SectionCard(title = "语音识别引擎") {
            SpeechEngine.entries.forEach { e ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { SpeechEngineStore.setEngine(e) }
                        .padding(vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = speechEngine == e,
                        onClick = { SpeechEngineStore.setEngine(e) },
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = spacing.xs),
                    ) {
                        Text(text = e.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = e.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            when {
                speechEngine == SpeechEngine.AI && !aiConfig.isTranscriptionConfigured ->
                    Text(
                        text = "⚠ AI 语音识别需要先在「AI 接口设置」填写 API Key 与语音转文字模型（如 whisper-1）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )

                speechEngine == SpeechEngine.OFFLINE ->
                    Text(
                        text = "离线引擎内置英文模型 vosk-model-small-en-us-0.15（68MB），首次使用自动解包到应用目录，完全无需联网；中文语音笔记会自动改用 AI（已配置时）或系统引擎。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
            }
        }

        // ---------- 朗读语音（TTS） ----------
        SectionCard(title = "朗读语音（TTS）") {
            TtsEngine.entries.forEach { e ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { TtsEngineStore.setEngine(e) }
                        .padding(vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = ttsEngine == e,
                        onClick = { TtsEngineStore.setEngine(e) },
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = spacing.xs),
                    ) {
                        Text(text = e.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = e.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = { speaker.speak("Hello! Welcome to Lexue. Let's learn English together.") },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("🔊 试听当前语音") }
            Text(
                text = if (ttsEngine == TtsEngine.NATURAL) {
                    "当前：自然语音 Piper en_US-amy-medium（离线）；首次朗读会先加载模型 1–2 秒，加载失败会自动回退系统语音。"
                } else {
                    "当前：系统语音（手机自带 TTS）。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---------- 笔记与文库 ----------
        SectionCard(title = "笔记与文库") {
            SettingsRow(
                title = "个人文库",
                subtitle = "OCR / AI 整理 / 手写笔记都存在这里",
                onClick = onOpenLibrary,
            )
            HorizontalDivider()
            SettingsRow(
                title = "笔记 OCR 识别",
                subtitle = "选图片 → 离线 Tesseract 中文/英文 OCR → （可选）AI 整理 → 保存到文库",
                onClick = onOpenOcr,
            )
        }

        // ---------- 数据与备份 ----------
        SectionCard(title = "数据与备份") {
            SettingsRow(
                title = "备份与恢复",
                subtitle = "本地导出/导入 + WebDAV 云备份（不含 AI API Key）",
                onClick = onOpenBackup,
            )
        }

        // ---------- 学习提醒 ----------
        SectionCard(title = "学习提醒") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "每日定时提醒", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "每天到点发一条本地通知，提醒你完成今天的单词目标",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = reminder.enabled,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            ReminderStore.update(context, reminder.copy(enabled = false))
                            reminderNotice = null
                        } else {
                            val needPerm = Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            if (needPerm) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                ReminderStore.update(context, reminder.copy(enabled = true))
                                reminderNotice = null
                            }
                        }
                    },
                )
            }
            if (reminder.enabled) {
                HorizontalDivider()
                SettingsRow(
                    title = "提醒时间",
                    subtitle = String.format(Locale.US, "%02d:%02d · 点此修改", reminder.hour, reminder.minute),
                    onClick = {
                        hourText = reminder.hour.toString()
                        minuteText = reminder.minute.toString()
                        showTimeDialog = true
                    },
                )
            }
            reminderNotice?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        // ---------- 关于 ----------
        SectionCard(title = "关于") {
            InfoRow("应用", "乐学（基于 lexue-english 渐进重制）")
            InfoRow("版本", "${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）")
            InfoRow("主壳", "Gradle · Kotlin · Jetpack Compose")
            InfoRow("旧版基线", "lexue-english v1.3.1")
        }
    }

    if (showTimeDialog) {
        val h = hourText.toIntOrNull()
        val m = minuteText.toIntOrNull()
        val valid = h != null && h in 0..23 && m != null && m in 0..59
        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            title = { Text("提醒时间") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = "24 小时制，例如晚上 8 点填 20:00",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { s -> hourText = s.filter { it.isDigit() }.take(2) },
                            modifier = Modifier.weight(1f),
                            label = { Text("小时") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        OutlinedTextField(
                            value = minuteText,
                            onValueChange = { s -> minuteText = s.filter { it.isDigit() }.take(2) },
                            modifier = Modifier.weight(1f),
                            label = { Text("分钟") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                    if (!valid) {
                        Text(
                            text = "请输入 0–23 的小时和 0–59 的分钟",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (valid && h != null && m != null) {
                            ReminderStore.update(
                                context,
                                ReminderSettings(enabled = true, hour = h, minute = m),
                            )
                            showTimeDialog = false
                        }
                    },
                    enabled = valid,
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showTimeDialog = false }) { Text("取消") }
            },
        )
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