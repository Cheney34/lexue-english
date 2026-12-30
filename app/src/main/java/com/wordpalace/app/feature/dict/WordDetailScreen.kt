package com.wordpalace.app.feature.dict

import android.Manifest
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.ai.AiClient
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.ai.AiGrading
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.speech.SpeechSessionFactory
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.cardStateLabel
import com.wordpalace.app.feature.speech.PronunciationDialog
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 词条详情（2.1）：释义 / 标签 / 朗读 / 跟读评测 / 加入生词本 / 学习进度 /
 * 单词笔记（支持语音转文字）/ AI 扩展讲解（调用个人 AI API）。
 */
@Composable
fun WordDetailScreen(
    word: String,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val aiConfig by AiConfigStore.config.collectAsStateWithLifecycle()
    val bank = if (ready) StudyStore.bank else null
    val entry = remember(word, ready) { bank?.lemma(word) ?: bank?.lookup(word) }
    val card = cards.firstOrNull { it.id == word.lowercase() }
    val tags = remember(entry, ready) { bank?.tagNames(entry?.tag ?: "") ?: emptyList() }

    var adding by remember { mutableStateOf(false) }
    var showSpeak by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var voicePartial by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var voiceFinal by remember { mutableStateOf<String?>(null) }
    var micGranted by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiText by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showVoice = true else voiceError = "需要麦克风权限才能语音记笔记"
    }

    // 语音转文字（笔记）：zh-CN 识别，结果追加到卡片 note（引擎按「我的 → 语音识别引擎」自动选择）
    val voiceListener = remember {
        SpeechSessionFactory.create(
            context = context.applicationContext,
            languageTag = "zh-CN",
            onPartial = { voicePartial = it },
            onFinal = { heard -> voiceFinal = heard },
            onError = { msg -> voiceError = msg },
        )
    }
    DisposableEffect(Unit) {
        onDispose { voiceListener.destroy() }
    }
    LaunchedEffect(showVoice) {
        if (showVoice) {
            voicePartial = ""
            voiceFinal = null
            voiceError = null
            voiceListener.start()
        }
    }
    // 识别到最终文本 → 保存到笔记
    LaunchedEffect(voiceFinal) {
        val text = voiceFinal
        val c = card
        if (text != null && c != null) {
            val merged = if (c.note.isBlank()) text.trim() else c.note.trimEnd() + "\n" + text.trim()
            StudyStore.updateCardNote(c.id, merged)
            showVoice = false
            voiceFinal = null
        }
    }

    fun runAiExplain() {
        if (aiLoading) return
        val cfg = AiConfigStore.config.value
        if (!cfg.isConfigured) {
            aiError = "尚未配置 AI API"
            return
        }
        aiLoading = true
        aiError = null
        aiText = null
        scope.launch {
            val res = AiClient.chat(
                config = cfg,
                messages = listOf(
                    AiClient.Message("system", AiGrading.SYSTEM_TEACHER),
                    AiClient.Message("user", AiGrading.wordPrompt(word)),
                ),
                maxTokens = 600,
                temperature = 0.4,
            )
            res.fold(
                onSuccess = { aiText = it },
                onFailure = { aiError = it.message ?: "AI 请求失败" },
            )
            aiLoading = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = if (card == null) "词典" else "生词本",
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        SectionCard(title = "词条") {
            Text(text = word, style = MaterialTheme.typography.headlineMedium)
            if (!entry?.phonetic.isNullOrEmpty()) {
                Text(
                    text = "[${entry?.phonetic}]",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (tags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    tags.forEach { tag -> TagChip(tag) }
                }
            }
            Text(
                text = entry?.trans?.ifEmpty { null } ?: "离线词库未收录该词",
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { speaker.speak(word) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(text = " 朗读", modifier = Modifier.padding(start = spacing.xxs))
                }
                TextButton(onClick = { showSpeak = true }) {
                    Text(text = "🎤 跟读评测")
                }
            }
        }

        if (card == null) {
            Button(
                onClick = {
                    if (!adding) {
                        adding = true
                        scope.launch {
                            StudyStore.addWord(word)
                            adding = false
                        }
                    }
                },
                enabled = !adding,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("加入生词本") }
        } else {
            SectionCard(title = "学习进度") {
                InfoRow("状态", cardStateLabel(card))
                InfoRow("下次复习", formatDue(card.due))
                InfoRow("已答对", "${card.reps} 次 · 间隔 ${card.interval} 天")
                InfoRow("难度因子", String.format(Locale.US, "%.2f", card.ease))
                TextButton(onClick = { scope.launch { StudyStore.deleteCard(card.id) } }) {
                    Text("从生词本移除")
                }
            }

            // ---------- 笔记（手写 / 语音转文字） ----------
            SectionCard(title = "单词笔记") {
                if (card.note.isNotBlank()) {
                    Text(text = card.note, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        text = "还没有笔记。可以用语音说一句话，自动转成文字记在这里。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    OutlinedButton(onClick = {
                        if (!voiceListener.isAvailable()) {
                            voiceError = "本机没有可用的语音识别服务"
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) { Text("🎤 语音记笔记") }
                    if (card.note.isNotBlank()) {
                        TextButton(onClick = { scope.launch { StudyStore.updateCardNote(card.id, "") } }) {
                            Text("清空笔记")
                        }
                    }
                }
                voiceError?.let {
                    Text(text = "⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // ---------- AI 扩展讲解 ----------
        SectionCard(title = "AI 扩展讲解") {
            if (!aiConfig.isConfigured) {
                Text(
                    text = "配置你自己的 AI API 后，可以让 AI 给出词性释义、3 个例句、记忆方法和词根词缀。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("去配置 AI API")
                }
            } else {
                when {
                    aiLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "  AI 正在讲解…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    aiText != null -> Text(
                        text = aiText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Normal,
                    )
                }
                aiError?.let {
                    Text(text = "⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                PushButton(
                    text = if (aiText != null) "🤖 再讲一次" else "🤖 AI 讲解这个词",
                    onClick = { runAiExplain() },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DuoBlue,
                    shadowColor = DuoBlueShadow,
                    enabled = !aiLoading,
                    height = 46.dp,
                )
            }
        }
    }

    if (showSpeak) {
        PronunciationDialog(
            word = word,
            phonetic = entry?.phonetic.orEmpty(),
            onSpeak = { speaker.speak(word) },
            onDismiss = { showSpeak = false },
        )
    }

    if (showVoice) {
        Dialog(
            onDismissRequest = {
                showVoice = false
                voiceListener.stop()
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(text = "语音记笔记", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "请说出要记在「$word」下面的笔记…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(text = "🎙️", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = voicePartial.ifEmpty { "正在聆听…" },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    TextButton(onClick = {
                        showVoice = false
                        voiceListener.stop()
                    }) { Text("取消") }
                }
            }
        }
    }
}

@Composable
private fun TagChip(text: String) {
    val spacing = LocalLeXueSpacing.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val spacing = LocalLeXueSpacing.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = spacing.xxs), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = spacing.md),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

private fun formatDue(due: Long, now: Long = System.currentTimeMillis()): String {
    if (due <= now) return "现在"
    val diff = due - now
    return when {
        diff < 3600_000L -> "${(diff / 60000L).coerceAtLeast(1)} 分钟后"
        diff < 86400_000L -> "${diff / 3600000L} 小时后"
        else -> "${diff / 86400_000L} 天后"
    }
}