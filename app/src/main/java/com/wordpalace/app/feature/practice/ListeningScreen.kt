package com.wordpalace.app.feature.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.content.ReciteSentences
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.gamify.GamifyStore
import com.wordpalace.app.core.mistake.MistakeStore
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.LessonQuiz
import com.wordpalace.app.core.study.ListenMode
import com.wordpalace.app.core.study.ListenQuizItem
import com.wordpalace.app.core.study.ListeningQuiz
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.WordEntry
import com.wordpalace.app.ui.components.LeXueProgressBar
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/**
 * 听力练习（2.9）：三种模式，每组 10 题
 * - 听单词：听发音选中文意思（答完显示单词；错题进错题本）
 * - 听句子选意思：听英文句子，选正确的中文翻译
 * - 听句子填词：听完整句子，在挖空的句子里选出缺少的单词
 * 答对 +10 XP，结束可「再来一组」。
 */
@Composable
fun ListeningScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val bank = if (ready) StudyStore.bank else null

    val pool: List<WordEntry> = remember(ready, cards.size, settings.bookId) {
        val b = if (ready) StudyStore.bank else null
        val book = b?.bookEntries(settings.bookId).orEmpty()
        val learned = cards.map { it.word.lowercase() }.toSet()
        val learnedInBook = book.filter { it.word.lowercase() in learned }
        when {
            learnedInBook.size >= 10 -> learnedInBook
            book.isNotEmpty() -> book
            else -> cards.map { WordEntry(0, it.word, it.phonetic, it.trans, "", 0) }
        }
    }
    val bookWords = remember(ready, settings.bookId) {
        (if (ready) StudyStore.bank else null)?.bookEntries(settings.bookId).orEmpty().take(100).map { it.word }
    }

    var mode by remember { mutableStateOf(ListenMode.WORD) }
    var round by remember { mutableIntStateOf(0) }
    var idx by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    var answered by remember { mutableStateOf(false) }
    var correctCount by remember { mutableIntStateOf(0) }
    var xpEarned by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var cardIds by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val quiz: List<ListenQuizItem> = remember(mode, round, pool, bookWords) {
        when (mode) {
            ListenMode.WORD -> {
                if (pool.isEmpty()) emptyList() else {
                    val rnd = kotlin.random.Random(round * 31 + 9)
                    val picked = pool.shuffled(rnd).take(10)
                    val extras = pool.filter { p -> picked.none { it.word == p.word } }.shuffled(rnd).take(24)
                    LessonQuiz.buildListening(picked, extras, count = 10, seed = round * 97L + 5L).map { q ->
                        ListenQuizItem(
                            mode = ListenMode.WORD,
                            audio = q.word,
                            prompt = "听单词发音，选择正确的中文意思",
                            answer = q.answer,
                            options = q.options,
                            explanation = "单词：${q.word}" + if (q.phonetic.isNotBlank()) " [${q.phonetic}]" else "",
                        )
                    }
                }
            }
            ListenMode.SENTENCE_MEANING -> ListeningQuiz.sentenceMeaning(ReciteSentences.all, count = 10, seed = round * 47L + 11L)
            ListenMode.SENTENCE_CLOZE -> ListeningQuiz.sentenceCloze(ReciteSentences.all, extraWords = bookWords, count = 10, seed = round * 47L + 19L)
        }
    }

    LaunchedEffect(mode, round, quiz) {
        if (mode != ListenMode.WORD || quiz.isEmpty()) {
            cardIds = emptyMap()
            return@LaunchedEffect
        }
        val map = HashMap<String, String>()
        for (item in quiz) {
            val c = StudyStore.addWord(item.audio, source = "book")
            if (c != null) map[item.audio] = c.id
        }
        cardIds = map
    }

    val current = quiz.getOrNull(idx)
    LaunchedEffect(idx, quiz, finished, mode) {
        if (!finished && current != null) speaker.speak(current.audio)
    }

    fun choose(option: String, item: ListenQuizItem) {
        if (answered) return
        answered = true
        selected = option
        val correct = option == item.answer
        if (correct) {
            FeedbackSounds.playCorrect(context)
            correctCount += 1
            xpEarned += 10
            if (item.mode == ListenMode.WORD) {
                MistakeStore.recordCorrect(item.audio)
                val id = cardIds[item.audio]
                if (id != null) scope.launch { StudyStore.recordAnswer(id, 2) } else scope.launch { GamifyStore.addXp(10) }
            } else {
                scope.launch { GamifyStore.addXp(10) }
            }
        } else {
            FeedbackSounds.playWrong(context)
            if (item.mode == ListenMode.WORD) {
                MistakeStore.recordWrong(item.audio, item.answer, "", "听力")
                val id = cardIds[item.audio]
                if (id != null) scope.launch { StudyStore.recordAnswer(id, 0) }
            }
        }
    }

    fun next() {
        if (!answered) return
        if (idx + 1 >= quiz.size) finished = true else {
            idx += 1
            selected = null
            answered = false
        }
    }

    fun restart() {
        round += 1
        idx = 0
        selected = null
        answered = false
        correctCount = 0
        xpEarned = 0
        finished = false
    }

    fun switchMode(nextMode: ListenMode) {
        if (nextMode == mode) return
        mode = nextMode
        round = 0
        idx = 0
        selected = null
        answered = false
        correctCount = 0
        xpEarned = 0
        finished = false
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
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "听力练习", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            if (!finished && quiz.isNotEmpty()) {
                Text(text = "⚡ $xpEarned", style = MaterialTheme.typography.labelLarge, color = DuoBlue, fontWeight = FontWeight.Bold)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
            ListenMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { switchMode(m) },
                    label = { Text(m.label, maxLines = 1) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when {
            mode == ListenMode.WORD && pool.isEmpty() -> {
                SectionCard(title = "还没有可听力的单词") {
                    Text(text = "当前词书或生词本里还没有单词，请先在「我的 → 词书」选择词书。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
                }
            }

            finished -> SectionCard(title = "听力练习完成") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(text = if (correctCount == quiz.size) "🏆" else "🎧", style = MaterialTheme.typography.headlineMedium)
                    Text(text = "${mode.label} · 答对 $correctCount / ${quiz.size} 题", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(text = "+$xpEarned XP" + if (mode == ListenMode.WORD) " · 错题已进入错题本" else "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PushButton(
                        text = "🎧 再来一组",
                        onClick = { restart() },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DuoBlue,
                        shadowColor = DuoBlueShadow,
                    )
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
                }
            }

            current != null -> {
                val item = current
                Text(text = "第 ${idx + 1} / ${quiz.size} 题", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LeXueProgressBar(progress = (idx + if (answered) 1 else 0).toFloat() / quiz.size.toFloat(), color = DuoBlue)

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text(text = "🎧 ${item.prompt}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        Text(text = "🔊", style = MaterialTheme.typography.headlineMedium)
                        TextButton(onClick = { speaker.speak(item.audio) }) { Text("🔁 再听一遍") }
                        if (item.mode == ListenMode.SENTENCE_CLOZE) {
                            Text(
                                text = item.prompt,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (answered) {
                            Text(
                                text = item.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    item.options.forEach { opt ->
                        val isAnswer = opt == item.answer
                        val isPicked = opt == selected
                        val bg = when {
                            !answered -> MaterialTheme.colorScheme.surfaceContainerLow
                            isAnswer -> DuoGreen.copy(alpha = 0.85f)
                            isPicked -> DuoRed.copy(alpha = 0.85f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val fg = if (answered && (isAnswer || isPicked)) Color.White else MaterialTheme.colorScheme.onSurface
                        OutlinedButton(
                            onClick = { choose(opt, item) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !answered,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = bg,
                                contentColor = fg,
                                disabledContainerColor = bg,
                                disabledContentColor = fg,
                            ),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Text(text = opt, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                }

                if (answered) {
                    val correct = selected == item.answer
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = if (correct) DuoGreen.copy(alpha = 0.18f) else DuoRed.copy(alpha = 0.16f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = if (correct) "✅ 听对了！+10 XP" else "❌ 正确答案：${item.answer}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (correct) DuoGreen else DuoRed,
                            )
                            PushButton(
                                text = if (idx + 1 >= quiz.size) "查看结果" else "继续",
                                onClick = { next() },
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (correct) DuoGreen else DuoRed,
                                shadowColor = if (correct) DuoGreenShadow else DuoRed.copy(alpha = 0.6f),
                                height = 46.dp,
                            )
                        }
                    }
                } else {
                    Text(text = "没听清可以点「再听一遍」，选完立即知道对错", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            else -> {
                SectionCard(title = "本组题目准备中") {
                    Text(text = "题库为空，请检查词书或句库是否已加载。", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
                }
            }
        }
    }
}
