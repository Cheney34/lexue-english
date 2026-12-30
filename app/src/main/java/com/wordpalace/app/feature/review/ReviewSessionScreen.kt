package com.wordpalace.app.feature.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.study.Card
import com.wordpalace.app.core.mistake.MistakeStore
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.feature.speech.PronunciationDialog
import android.widget.Toast
import kotlinx.coroutines.launch

/**
 * 复习会话（2.0 原生版，对齐旧版 view-review.js 的 renderSession）：
 * 翻面 → 四档评分（忘记了 / 模糊 / 记得 / 太简单）→ 忘记重排队尾 → 自动发音 → 完成汇总。
 */
@Composable
fun ReviewSessionScreen(
    mode: String,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val speaker = rememberSpeaker()

    var activeMode by remember { mutableStateOf(mode) }
    var sessionKey by rememberSaveable { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var empty by remember { mutableStateOf(false) }
    var queue by remember { mutableStateOf<List<Card>>(emptyList()) }
    var idx by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    var done by remember { mutableIntStateOf(0) }
    var again by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showSpeak by remember { mutableStateOf(false) }

    LaunchedEffect(activeMode, sessionKey) {
        loading = true
        empty = false
        finished = false
        queue = emptyList()
        idx = 0
        flipped = false
        done = 0
        again = 0
        busy = false
        showSpeak = false
        val q = if (activeMode == "new") StudyStore.startNewWords() else StudyStore.buildReviewQueue()
        queue = q
        loading = false
        empty = q.isEmpty()
    }

    fun onGrade(grade: Int) {
        if (busy || !flipped) return
        val card = queue.getOrNull(idx) ?: return
        // 2.4：作答反馈（视觉 Toast + 正确「叮」/ 错误提示音）
        val msg = when (grade) {
            0 -> "❌ 忘记了 · 10 分钟后再来"
            1 -> "🤔 模糊 · +6 XP"
            2 -> "✅ 记得 · +10 XP"
            else -> "🌟 太简单 · +12 XP"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        if (grade == 0) FeedbackSounds.playWrong(context) else FeedbackSounds.playCorrect(context)
        if (grade == 0) MistakeStore.recordWrong(card.word, card.trans, card.phonetic, "复习") else MistakeStore.recordCorrect(card.word)
        busy = true
        scope.launch {
            val updated = StudyStore.recordAnswer(card.id, grade)
            done += 1
            if (grade == 0) again += 1
            val newQueue = if (grade == 0 && updated != null) queue + updated else queue
            queue = newQueue
            flipped = false
            val next = idx + 1
            idx = next
            if (next >= newQueue.size) finished = true
            busy = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md, bottom = spacing.xl),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onExit) { Text("结束") }
            Text(
                text = if (activeMode == "new") "学新词" else "复习",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (queue.isEmpty()) "" else "${minOf(idx + 1, queue.size)} / ${queue.size}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            empty -> Column(
                modifier = Modifier.fillMaxSize().padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (activeMode == "new") "当前词书已经全部学过了" else "没有需要复习的内容",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (activeMode == "new") "去「词书」里换一本，或明天再来学新词。" else "可以学几个新词，或稍后回来。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = spacing.sm),
                )
                Button(onClick = onExit, modifier = Modifier.padding(top = spacing.xl)) { Text("返回") }
            }

            finished -> Column(
                modifier = Modifier.fillMaxSize().padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(text = "🎉", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "本组复习完成",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = spacing.md),
                )
                Text(
                    text = "共作答 $done 次 · 需要加强 $again 次",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing.sm),
                )
                Button(
                    onClick = { activeMode = "due"; sessionKey += 1 },
                    modifier = Modifier.fillMaxWidth().padding(top = spacing.xl),
                ) { Text("再来一组") }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().padding(top = spacing.sm),
                ) { Text("返回") }
            }

            else -> {
                val card = queue.getOrNull(idx)
                if (card != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = spacing.lg)
                    ) {
                        ElevatedCard(
                            onClick = {
                                if (!flipped) {
                                    flipped = true
                                    if (settings.autoSpeak) speaker.speak(card.word)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            shape = MaterialTheme.shapes.extraLarge,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(spacing.xl),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = if (flipped) Arrangement.Top else Arrangement.Center,
                            ) {
                                Text(
                                    text = card.word,
                                    style = MaterialTheme.typography.headlineMedium,
                                    textAlign = TextAlign.Center,
                                )
                                if (card.phonetic.isNotEmpty()) {
                                    Text(
                                        text = "[${card.phonetic}]",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = spacing.xs),
                                    )
                                }
                                if (!flipped) {
                                    Text(
                                        text = "点一下卡片看释义",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = spacing.xl),
                                    )
                                } else {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = spacing.lg))
                                    Text(
                                        text = card.trans.ifEmpty { "（暂无释义）" },
                                        style = MaterialTheme.typography.bodyLarge,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (card.note.isNotBlank()) {
                                        Text(
                                            text = card.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = spacing.sm),
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { speaker.speak(card.word) }) { Text("朗读") }
                                        TextButton(onClick = { showSpeak = true }) { Text("🎤 跟读打分") }
                                    }
                                }
                            }
                        }
                    }
                    if (flipped) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            GradeButton("忘记了", 0, ::onGrade, Modifier.weight(1f), isError = true)
                            GradeButton("模糊", 1, ::onGrade, Modifier.weight(1f))
                            GradeButton("记得", 2, ::onGrade, Modifier.weight(1f))
                            GradeButton("太简单", 3, ::onGrade, Modifier.weight(1f))
                        }
                        if (showSpeak) {
                            PronunciationDialog(
                                word = card.word,
                                phonetic = card.phonetic,
                                onSpeak = { speaker.speak(card.word) },
                                onDismiss = { showSpeak = false },
                            )
                        }
                    } else {
                        Text(
                            text = "翻面后按印象打分：忘记了会重排到本组末尾再考一次",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(bottom = spacing.md),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeButton(
    label: String,
    grade: Int,
    onGrade: (Int) -> Unit,
    modifier: Modifier,
    isError: Boolean = false,
) {
    val colors = if (isError) {
        ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    } else {
        ButtonDefaults.buttonColors()
    }
    Button(
        onClick = { onGrade(grade) },
        modifier = modifier.height(48.dp),
        colors = colors,
        contentPadding = PaddingValues(0.dp),
    ) { Text(label) }
}
