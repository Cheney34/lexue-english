package com.wordpalace.app.feature.mistake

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.mistake.MistakeEntry
import com.wordpalace.app.core.mistake.MistakeLogic
import com.wordpalace.app.core.mistake.MistakeStore
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.LessonQuiz
import com.wordpalace.app.core.study.QuizQuestion
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.WordEntry
import com.wordpalace.app.ui.components.LeXueProgressBar
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/**
 * 错题本（2.8）：收集复习 / 拼写 / 学习路径 / 听力答错的单词。
 * - 列表：单词、音标、释义、错了几次、来源、连对进度（0/2、1/2）
 * - 重练：四选一选中文意思；答对累计连对，连续答对 2 次自动移出错题本；答错次数 +1
 * - 支持单个移除 / 清空（二次确认）
 */
@Composable
fun MistakeBookScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    val items by MistakeStore.items.collectAsStateWithLifecycle()
    val sorted = remember(items) { MistakeLogic.sorted(items) }
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()

    var practicing by remember { mutableStateOf(false) }
    var quizRound by remember { mutableIntStateOf(0) }
    var idx by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    var answered by remember { mutableStateOf(false) }
    var correctCount by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val quiz: List<QuizQuestion> = remember(items, quizRound, ready, settings.bookId) {
        val pool = sorted.filter { it.trans.isNotBlank() }.take(20)
        if (pool.isEmpty()) return@remember emptyList()
        val entries = pool.mapIndexed { i, e -> WordEntry(i, e.word, e.phonetic, e.trans, "", 0) }
        val extra = (if (ready) StudyStore.bank?.bookEntries(settings.bookId).orEmpty() else emptyList()).take(60)
        LessonQuiz.buildListening(entries, extra, count = entries.size, seed = quizRound * 53L + 7L)
    }

    fun startPractice() {
        if (quiz.isEmpty()) return
        practicing = true
        idx = 0
        selected = null
        answered = false
        correctCount = 0
        finished = false
    }

    fun choose(option: String, q: QuizQuestion) {
        if (answered) return
        answered = true
        selected = option
        val correct = option == q.answer
        if (correct) {
            FeedbackSounds.playCorrect(context)
            correctCount += 1
            MistakeStore.recordCorrect(q.word)
        } else {
            FeedbackSounds.playWrong(context)
            MistakeStore.recordWrong(q.word, q.trans, q.phonetic, "错题重练")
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
            IconButton(onClick = {
                if (practicing) practicing = false else onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = if (practicing) "错题重练" else "错题本",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            if (!practicing) {
                Text(
                    text = "共 ${sorted.size} 个",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when {
            // ---------- 重练模式 ----------
            practicing && finished -> SectionCard(title = "本轮错题重练完成") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(text = if (correctCount == quiz.size) "🏆" else "📕", style = MaterialTheme.typography.headlineMedium)
                    Text(text = "答对 $correctCount / ${quiz.size} 题", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "连续答对 2 次的错题会自动移出错题本；答错的题会保留并累计错误次数。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    PushButton(
                        text = if (sorted.isEmpty()) "错题已全部清空！" else "🔁 再练一轮（${sorted.size} 题）",
                        onClick = {
                            quizRound += 1
                            startPractice()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DuoGreen,
                        shadowColor = DuoGreenShadow,
                        enabled = sorted.isNotEmpty(),
                    )
                    OutlinedButton(onClick = { practicing = false }, modifier = Modifier.fillMaxWidth()) { Text("返回错题列表") }
                }
            }

            practicing && quiz.isNotEmpty() -> {
                val q = quiz[idx]
                Text(text = "第 ${idx + 1} / ${quiz.size} 题", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LeXueProgressBar(progress = (idx + if (answered) 1 else 0).toFloat() / quiz.size.toFloat(), color = DuoGold)

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text(text = "这个错题是什么意思？", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = q.word, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        if (q.phonetic.isNotBlank()) {
                            Text(text = "[${q.phonetic}]", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { speaker.speak(q.word) }) { Text("🔊 听发音") }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    q.options.forEach { opt ->
                        val isAnswer = opt == q.answer
                        val isPicked = opt == selected
                        val bg = when {
                            !answered -> MaterialTheme.colorScheme.surfaceContainerLow
                            isAnswer -> DuoGreen.copy(alpha = 0.85f)
                            isPicked -> DuoRed.copy(alpha = 0.85f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val fg = if (answered && (isAnswer || isPicked)) Color.White else MaterialTheme.colorScheme.onSurface
                        OutlinedButton(
                            onClick = { choose(opt, q) },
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
                    val correct = selected == q.answer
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
                                text = if (correct) "✅ 答对了！连对 +1（连续 2 次移出错题本）" else "❌ 正确答案：${q.answer}",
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
                }
            }

            practicing && quiz.isEmpty() -> {
                SectionCard(title = "错题暂时不能重练") {
                    Text(text = "错题本里的单词缺少中文释义，先去复习或词典里补全后再来。", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { practicing = false }, modifier = Modifier.fillMaxWidth()) { Text("返回错题列表") }
                }
            }

            // ---------- 列表模式 ----------
            sorted.isEmpty() -> SectionCard(title = "错题本是空的") {
                Text(
                    text = "复习选「忘记」、拼写答错、学习路径 / 听力答错时，单词会自动收进这里。连续答对 2 次就会移出错题本。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
            }

            else -> {
                PushButton(
                    text = if (quiz.isEmpty()) "暂无可重练的错题" else "▶️ 重练错题（${minOf(sorted.count { it.trans.isNotBlank() }, 20)} 题）",
                    onClick = { startPractice() },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DuoGold,
                    shadowColor = DuoGold.copy(alpha = 0.55f),
                    enabled = quiz.isNotEmpty(),
                    height = 48.dp,
                )
                Text(
                    text = "连续答对 2 次的错题自动移出；答错一次错误次数 +1。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                sorted.forEach { e: MistakeEntry ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(spacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = e.word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    if (e.phonetic.isNotBlank()) {
                                        Text(text = " [${e.phonetic}]", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(text = e.trans.ifBlank { "（暂无释义）" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "错 ${e.wrongCount} 次" +
                                        (if (e.lastSource.isNotBlank()) " · 来源：${e.lastSource}" else "") +
                                        " · 连对 ${e.correctStreak}/${MistakeLogic.MASTER_STREAK}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { speaker.speak(e.word) }) { Text("🔊") }
                            TextButton(onClick = { MistakeStore.remove(e.word) }) { Text("移除", color = DuoRed) }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("清空错题本", color = DuoRed) }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空错题本？") },
            text = { Text("所有 ${sorted.size} 条错题记录会被删除，且不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    MistakeStore.clear()
                    confirmClear = false
                }) { Text("确认清空", color = DuoRed) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
}
