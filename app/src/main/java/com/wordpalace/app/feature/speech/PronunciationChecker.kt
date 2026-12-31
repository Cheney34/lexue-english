package com.wordpalace.app.feature.speech

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.speech.PronounceResult
import com.wordpalace.app.core.speech.PronunciationScore
import com.wordpalace.app.core.speech.SpeechEngineStore
import com.wordpalace.app.core.speech.SpeechSessionFactory
import com.wordpalace.app.ui.components.PushButton

/**
 * 跟读评测面板：麦克风 → 语音识别引擎（默认离线 Vosk，可在「我的 → 语音识别引擎」切换系统 / AI）→
 * 与目标单词做编辑距离对齐 → 0~100 分 + 逐字母着色。需要 RECORD_AUDIO 运行权限（首次点击时申请）。
 */
@Composable
fun PronunciationChecker(
    word: String,
    modifier: Modifier = Modifier,
    isSentence: Boolean = false,
    onScored: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var listening by remember(word, isSentence) { mutableStateOf(false) }
    var partial by remember(word, isSentence) { mutableStateOf("") }
    var result by remember(word, isSentence) { mutableStateOf<PronounceResult?>(null) }
    var error by remember(word, isSentence) { mutableStateOf<String?>(null) }
    val engine by SpeechEngineStore.state.collectAsStateWithLifecycle()

    val listener = remember(word, isSentence, engine) {
        SpeechSessionFactory.create(
            context = context.applicationContext,
            languageTag = "en-US",
            onPartial = { partial = it },
            onFinal = { heard ->
                partial = heard
                val r = if (isSentence) PronunciationScore.evaluateSentence(word, heard) else PronunciationScore.evaluate(word, heard)
                result = r
                listening = false
                if (r.score >= 75) FeedbackSounds.playCorrect(context) else FeedbackSounds.playWrong(context)
                onScored(r.score)
            },
            onError = { msg ->
                error = msg
                listening = false
            },
        )
    }
    DisposableEffect(word, isSentence, engine) {
        onDispose { listener.destroy() }
    }

    fun begin() {
        error = null
        result = null
        partial = ""
        if (!listener.isAvailable()) {
            error = "当前没有可用的语音识别服务"
            return
        }
        listening = true
        listener.start()
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (granted) begin() else error = "需要麦克风权限才能评测发音"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val r = result
        if (r == null) {
            Text(
                text = if (isSentence) "读出这个句子，识别后自动打分" else "读出这个单词，识别后自动打分",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PushButton(
                text = if (listening) "正在聆听…" else "🎤 按一下开始跟读",
                onClick = {
                    if (!listening) {
                        if (hasPermission) begin() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                containerColor = DuoBlue,
                shadowColor = DuoBlueShadow,
                enabled = !listening,
                height = 48.dp,
            )
            if (listening) {
                Text(text = if (isSentence) "请清晰读出整个句子…" else "请清晰读出单词…", style = MaterialTheme.typography.bodySmall)
            }
            if (partial.isNotEmpty()) {
                Text(text = "识别中：$partial", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            val scoreColor: Color = when {
                r.score >= 75 -> DuoGreen
                r.score >= 50 -> DuoGold
                else -> DuoRed
            }
            Text(
                text = "${r.score} 分",
                style = MaterialTheme.typography.headlineMedium,
                color = scoreColor,
                fontWeight = FontWeight.Bold,
            )
            Text(text = r.verdict, style = MaterialTheme.typography.titleSmall)
            if (r.words.isNotEmpty()) {
                Text(
                    text = buildAnnotatedString {
                        r.words.forEachIndexed { i, wf ->
                            if (i > 0) append(" ")
                            withStyle(
                                SpanStyle(
                                    color = if (wf.ok) DuoGreen else DuoRed,
                                    fontWeight = FontWeight.Bold,
                                )
                            ) { append(wf.word) }
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            } else {
                Text(
                    text = buildAnnotatedString {
                        r.letters.forEach { lf ->
                            withStyle(
                                SpanStyle(
                                    color = if (lf.ok) DuoGreen else DuoRed,
                                    fontWeight = FontWeight.Bold,
                                )
                            ) { append(lf.ch) }
                        }
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Text(
                text = "听到：${r.heard}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PushButton(
                text = "再读一次",
                onClick = { begin() },
                modifier = Modifier.fillMaxWidth(),
                containerColor = DuoBlue,
                shadowColor = DuoBlueShadow,
                height = 46.dp,
            )
        }
        error?.let {
            Text(
                text = "⚠ $it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** 弹窗版跟读评测（复习卡片 / 词条详情使用） */
@Composable
fun PronunciationDialog(
    word: String,
    phonetic: String = "",
    onSpeak: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = "跟读评测", style = MaterialTheme.typography.titleMedium)
                Text(text = word, style = MaterialTheme.typography.headlineMedium)
                if (phonetic.isNotEmpty()) {
                    Text(
                        text = "[$phonetic]",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onSpeak != null) {
                    TextButton(onClick = onSpeak) { Text("🔊 听示范") }
                }
                PronunciationChecker(word = word)
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }
    }
}