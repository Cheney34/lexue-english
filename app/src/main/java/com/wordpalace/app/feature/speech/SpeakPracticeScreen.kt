package com.wordpalace.app.feature.speech

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.content.ReciteSentences
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.WordEntry
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlin.math.roundToInt
import kotlin.random.Random

private data class SpeakItem(val text: String, val trans: String, val phonetic: String)

/**
 * 跟读评测练习（2.10）：
 * - 单词跟读：从当前词书（为空则生词本）随机抽题
 * - 句子跟读：从内置 24 句句库随机抽题
 * - 每轮随机练 10–20 个（题库不足则全部），逐个跟读打分（0–100），结束后给出平均分与各分数段统计
 */
@Composable
fun SpeakPracticeScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val speaker = rememberSpeaker()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val bank = if (ready) StudyStore.bank else null

    val wordPool: List<WordEntry> = remember(ready, settings.bookId, cards.size) {
        val book = (if (ready) StudyStore.bank else null)?.bookEntries(settings.bookId).orEmpty()
        if (book.isNotEmpty()) book
        else cards.map { WordEntry(0, it.word, it.phonetic, it.trans, "", 0) }
    }

    var mode by remember { mutableStateOf("words") }   // words / sentences
    var round by remember { mutableIntStateOf(0) }
    var idx by remember { mutableIntStateOf(0) }
    var currentScore by remember { mutableStateOf<Int?>(null) }
    var scores by remember { mutableStateOf<List<Int>>(emptyList()) }
    var finished by remember { mutableStateOf(false) }

    val sessionItems: List<SpeakItem> = remember(mode, round, wordPool) {
        val pool: List<SpeakItem> = if (mode == "words") {
            wordPool.map { SpeakItem(it.word, it.trans, it.phonetic) }
        } else {
            ReciteSentences.all.map { SpeakItem(it.en, it.zh, it.tag) }
        }
        if (pool.isEmpty()) emptyList() else {
            val rnd = Random(round * 37 + (if (mode == "words") 3 else 19))
            val count = minOf(pool.size, 10 + rnd.nextInt(11)) // 10..20 个
            pool.shuffled(rnd).take(count)
        }
    }

    LaunchedEffect(mode, round) {
        idx = 0
        currentScore = null
        scores = emptyList()
        finished = false
    }
    LaunchedEffect(idx) {
        currentScore = null
    }

    fun next() {
        val sc = currentScore ?: return
        val newScores = scores + sc
        scores = newScores
        if (idx + 1 >= sessionItems.size) {
            finished = true
        } else {
            idx += 1
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "跟读评测", style = MaterialTheme.typography.headlineSmall)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = mode == "words",
                onClick = { if (mode != "words") { mode = "words"; round = 0 } },
                label = { Text("单词跟读") },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = mode == "sentences",
                onClick = { if (mode != "sentences") { mode = "sentences"; round = 0 } },
                label = { Text("句子跟读") },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = "每轮随机练 10–20 个，逐个打分（0–100）；单词来自当前词书，句子来自内置 24 句实用句库。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when {
            sessionItems.isEmpty() -> SectionCard(title = "还没有可跟读的内容") {
                Text(text = "当前词书为空，请先在「我的 → 词书」选择词书。", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
            }

            finished -> {
                val avg = if (scores.isEmpty()) 0 else scores.average().roundToInt()
                val excellent = scores.count { it >= 90 }
                val good = scores.count { it >= 75 && it < 90 }
                val fair = scores.count { it >= 50 && it < 75 }
                val low = scores.count { it < 50 }
                SectionCard(title = "本轮跟读完成") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text(text = if (avg >= 75) "🏆" else "🎤", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "共 ${scores.size} ${if (mode == "words") "个单词" else "个句子"} · 平均 $avg 分",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "90+ 很棒 $excellent 个 · 75–89 不错 $good 个 · 50–74 接近 $fair 个 · 50 以下 $low 个",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        PushButton(
                            text = "🔁 再来一组（随机 10–20 个）",
                            onClick = { round += 1 },
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = DuoBlue,
                            shadowColor = DuoBlueShadow,
                        )
                        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
                    }
                }
            }

            else -> {
                val item = sessionItems.getOrNull(idx) ?: sessionItems.first()
                val isSentence = mode == "sentences"
                SectionCard(title = "第 ${idx + 1} / ${sessionItems.size} 个") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        if (isSentence) {
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = item.trans,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Text(text = "#${item.phonetic}", style = MaterialTheme.typography.labelSmall, color = DuoBlue)
                        } else {
                            Text(text = item.text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            if (item.phonetic.isNotEmpty()) {
                                Text(
                                    text = "[${item.phonetic}]",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = item.trans,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { speaker.speak(item.text) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("🔊 听示范") }

                PronunciationChecker(
                    word = item.text,
                    modifier = Modifier.fillMaxWidth(),
                    isSentence = isSentence,
                    onScored = { currentScore = it },
                )

                if (currentScore == null) {
                    Text(
                        text = "按上面的按钮读出${if (isSentence) "句子" else "单词"}，识别并打分后即可进入下一个。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    PushButton(
                        text = if (idx + 1 >= sessionItems.size) "查看本轮成绩" else "下一个 →",
                        onClick = { next() },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DuoGreen,
                        shadowColor = DuoGreenShadow,
                        height = 48.dp,
                    )
                }

                Text(
                    text = "评测使用当前语音识别引擎（默认离线 Vosk，可在「我的 → 语音识别引擎」切换系统 / AI），把识别到的英文与目标内容比对后给出 0–100 分。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
