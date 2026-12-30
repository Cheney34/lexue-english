package com.wordpalace.app.feature.recite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.content.ReciteSentence
import com.wordpalace.app.core.content.ReciteSentences
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.WordEntry
import com.wordpalace.app.ui.components.LeXueProgressBar
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 随机朗诵（2.8）：
 * - 单词朗诵：从当前词书随机抽 10 个单词（音标 + 释义），可单个点读，也可一键连读 10 个词
 * - 句子朗诵：从内置 24 句实用英文句子随机抽一句，显示中英对照，可朗读与换一句
 */
@Composable
fun ReciteScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val bank = if (ready) StudyStore.bank else null

    var mode by remember { mutableStateOf("words") }

    // ---------- 单词朗诵状态 ----------
    val pool: List<WordEntry> = remember(ready, settings.bookId) {
        val b = if (ready) StudyStore.bank else null
        val book = b?.bookEntries(settings.bookId).orEmpty()
        if (book.isNotEmpty()) book
        else cards.map { WordEntry(0, it.word, it.phonetic, it.trans, "", 0) }
    }
    var round by remember { mutableIntStateOf(0) }
    val batch = remember(pool, round) {
        if (pool.isEmpty()) emptyList() else pool.shuffled(Random(round * 17 + 3)).take(10)
    }
    var playingIndex by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) {
        onDispose { job?.cancel() }
    }
    fun stopPlay() {
        job?.cancel()
        job = null
        playing = false
        playingIndex = -1
    }
    fun playAll() {
        if (batch.isEmpty()) return
        stopPlay()
        playing = true
        job = scope.launch {
            for ((i, e) in batch.withIndex()) {
                playingIndex = i
                speaker.speak(e.word)
                delay(2000)
            }
            playingIndex = -1
            playing = false
        }
    }

    // ---------- 句子朗诵状态 ----------
    var sentenceIdx by remember { mutableIntStateOf(Random.nextInt(ReciteSentences.all.size)) }
    LaunchedEffect(Unit) {
        // 进入句子模式时自动朗读一次当前句子
        if (mode == "sentences") speaker.speak(ReciteSentences.all[sentenceIdx].en)
    }
    fun nextSentence() {
        val n = ReciteSentences.all.size
        sentenceIdx = (sentenceIdx + 1 + Random.nextInt(maxOf(1, n - 1))) % n
        speaker.speak(ReciteSentences.all[sentenceIdx].en)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { stopPlay(); onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "随机朗诵", style = MaterialTheme.typography.headlineSmall)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = mode == "words",
                onClick = { mode = "words" },
                label = { Text("单词朗诵 · 随机 10 词") },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = mode == "sentences",
                onClick = {
                    mode = "sentences"
                    speaker.speak(ReciteSentences.all[sentenceIdx].en)
                },
                label = { Text("句子朗诵") },
                modifier = Modifier.weight(1f),
            )
        }

        if (mode == "words") {
            if (batch.isEmpty()) {
                SectionCard(title = "还没有可朗诵的单词") {
                    Text(text = "当前词书为空，请先在「我的 → 词书」选择词书。", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
                }
            } else {
                SectionCard(title = "本批随机 10 词") {
                    Text(
                        text = "从「${StudyStore.books.value.firstOrNull { it.id == settings.bookId }?.name ?: settings.bookId}」随机抽 10 个词，按顺序连读；点击单词也可以单独听。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LeXueProgressBar(
                        progress = if (playingIndex >= 0) (playingIndex + 1).toFloat() / batch.size.toFloat() else 0f,
                        color = DuoBlue,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
                        PushButton(
                            text = if (playing) "⏹ 停止连读" else "▶️ 连读这 10 个词",
                            onClick = { if (playing) stopPlay() else playAll() },
                            modifier = Modifier.weight(1f),
                            containerColor = DuoBlue,
                            shadowColor = DuoBlueShadow,
                            height = 46.dp,
                        )
                        OutlinedButton(
                            onClick = { stopPlay(); round += 1 },
                            modifier = Modifier.weight(1f),
                        ) { Text("🔀 换一批") }
                    }
                }

                batch.forEachIndexed { i, e ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = if (playingIndex == i) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${i + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (playingIndex == i) DuoBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = spacing.sm),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = e.word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    if (e.phonetic.isNotBlank()) {
                                        Text(
                                            text = " [${e.phonetic}]",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = e.trans,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { speaker.speak(e.word) }) { Text("🔊 听") }
                        }
                    }
                }
            }
        } else {
            val s: ReciteSentence = ReciteSentences.all[sentenceIdx]
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Text(
                        text = "句子朗诵 · ${sentenceIdx + 1} / ${ReciteSentences.all.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = s.en,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = s.zh,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "#${s.tag}",
                        style = MaterialTheme.typography.labelMedium,
                        color = DuoBlue,
                    )
                }
            }
            PushButton(
                text = "🔊 朗读这句",
                onClick = { speaker.speak(s.en) },
                modifier = Modifier.fillMaxWidth(),
                containerColor = DuoGreen,
                shadowColor = DuoGreenShadow,
                height = 48.dp,
            )
            OutlinedButton(
                onClick = { nextSentence() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("🔀 换一句并朗读") }
            Text(
                text = "句子朗诵使用当前朗读语音（默认 Piper 自然语音，可在「我的 → 朗读语音」切换）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
