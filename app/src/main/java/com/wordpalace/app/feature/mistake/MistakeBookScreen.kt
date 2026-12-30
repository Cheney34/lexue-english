package com.wordpalace.app.feature.mistake

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.mistake.MistakeEntry
import com.wordpalace.app.core.mistake.MistakeLogic
import com.wordpalace.app.core.mistake.MistakeQuiz
import com.wordpalace.app.core.mistake.MistakeQuizKind
import com.wordpalace.app.core.mistake.MistakeStore
import com.wordpalace.app.core.mistake.MistakeSummaryLogic
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.components.LeXueProgressBar
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/**
 * 错题本（2.9）：总结汇总 + 综合练习。
 * - 总结：错题总数、累计错误次数、来源分布、最容易错 Top3、待巩固数量
 * - 综合练习：选意思 / 听音选义 / 看中文拼写 三种题型轮换；连续答对 2 次自动移出，答错错误次数 +1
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
    val summary = remember(items) { MistakeSummaryLogic.summarize(items) }
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()

    var practicing by remember { mutableStateOf(false) }
    var quizRound by remember { mutableIntStateOf(0) }
    var idx by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    var spellInput by remember { mutableStateOf("") }
    var answered by remember { mutableStateOf(false) }
    var correctCount by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val extraTrans = remember(ready, settings.bookId) {
        (if (ready) StudyStore.bank?.bookEntries(settings.bookId).orEmpty() else emptyList()).take(80).map { it.trans }
    }
    val quiz = remember(items, quizRound, extraTrans) {
        MistakeQuiz.build(MistakeLogic.sorted(items), extraTrans, seed = quizRound * 53L + 7L)
    }
    val current = quiz.getOrNull(idx)

    LaunchedEffect(idx, quiz, practicing, finished) {
        val q = current ?: return@LaunchedEffect
        if (!finished && q.kind == MistakeQuizKind.LISTEN) speaker.speak(q.entry.word)
    }

    fun startPractice() {
        if (quiz.isEmpty()) return
        practicing = true
        idx = 0
        selected = null
        spellInput = ""
        answered = false
        correctCount = 0
        finished = false
    }

    fun settle(q: com.wordpalace.app.core.mistake.MistakeQuizQuestion, correct: Boolean, picked: String?) {
        if (answered) return
        answered = true
        selected = picked
        if (correct) {
            FeedbackSounds.playCorrect(context)
            correctCount += 1
            MistakeStore.recordCorrect(q.entry.word)
        } else {
            FeedbackSounds.playWrong(context)
            MistakeStore.recordWrong(q.entry.word, q.entry.trans, q.entry.phonetic, "错题重练")
        }
    }

    fun choose(option: String) {
        val q = current ?: return
        if (answered) return
        settle(q, option == q.answer, option)
    }

    fun submitSpell() {
        val q = current ?: return
        if (answered) return
        settle(q, spellInput.trim().equals(q.answer.trim(), ignoreCase = true), spellInput.trim())
    }

    fun next() {
        if (!answered) return
        if (idx + 1 >= quiz.size) finished = true else {
            idx += 1
            selected = null
            spellInput = ""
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
            IconButton(onClick = { if (practicing) practicing = false else onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = if (practicing) "错题综合练习" else "错题本",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            if (!practicing) {
                Text(text = "共 ${sorted.size} 个", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        when {
            practicing && finished -> SectionCard(title = "本轮错题综合练习完成") {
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
                        text = if (sorted.isEmpty()) "错题已全部清空！" else "🔁 再练一轮（${sorted.count { it.trans.isNotBlank() }.coerceAtMost(20)} 题）",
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

            practicing && current != null -> {
                val q = current
                val e = q.entry
                val kindName = when (q.kind) {
                    MistakeQuizKind.CHOICE -> "看词选义"
                    MistakeQuizKind.LISTEN -> "听音选义"
                    MistakeQuizKind.SPELL -> "看中文拼写"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "第 ${idx + 1} / ${quiz.size} 题 · $kindName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
                LeXueProgressBar(progress = (idx + if (answered) 1 else 0).toFloat() / quiz.size.toFloat(), color = DuoGold)

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        when (q.kind) {
                            MistakeQuizKind.CHOICE -> {
                                Text(text = "这个错题是什么意思？", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text = e.word, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                if (e.phonetic.isNotBlank()) Text(text = "[${e.phonetic}]", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { speaker.speak(e.word) }) { Text("🔊 听发音") }
                            }
                            MistakeQuizKind.LISTEN -> {
                                Text(text = "🎧 听发音，选择正确的中文意思", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text = "🔊", style = MaterialTheme.typography.headlineMedium)
                                TextButton(onClick = { speaker.speak(e.word) }) { Text("🔁 再听一遍") }
                                if (answered) {
                                    Text(text = "单词：${e.word}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            MistakeQuizKind.SPELL -> {
                                Text(text = "看中文，拼出英文单词", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text = e.trans, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Text(
                                    text = "共 ${e.word.length} 个字母 · 首字母 ${e.word.first().uppercase()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = { speaker.speak(e.word) }) { Text("🔊 听发音") }
                            }
                        }
                    }
                }

                if (q.kind == MistakeQuizKind.SPELL) {
                    OutlinedTextField(
                        value = spellInput,
                        onValueChange = { if (!answered) spellInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !answered,
                        label = { Text("输入英文拼写") },
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitSpell() }),
                    )
                    if (!answered) {
                        PushButton(
                            text = "检查拼写",
                            onClick = { submitSpell() },
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = DuoGreen,
                            shadowColor = DuoGreenShadow,
                            enabled = spellInput.isNotBlank(),
                        )
                    }
                } else {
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
                                onClick = { choose(opt) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !answered,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = bg,
                                    contentColor = fg,
                                    disabledContainerColor = bg,
                                    disabledContentColor = fg,
                                ),
                                shape = MaterialTheme.shapes.large,
                            ) { Text(text = opt, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp)) }
                        }
                    }
                }

                if (answered) {
                    val correct = when (q.kind) {
                        MistakeQuizKind.SPELL -> spellInput.trim().equals(q.answer.trim(), ignoreCase = true)
                        else -> selected == q.answer
                    }
                    val answerText = when (q.kind) {
                        MistakeQuizKind.SPELL -> e.word
                        MistakeQuizKind.LISTEN -> "${q.answer}（${e.word}）"
                        else -> q.answer
                    }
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
                                text = if (correct) "✅ 答对了！连对 +1（连续 2 次移出错题本）" else "❌ 正确答案：$answerText",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (correct) DuoGreen else DuoRed,
                            )
                            if (q.kind == MistakeQuizKind.SPELL && !correct) {
                                Text(text = "释义：${e.trans}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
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
                SectionCard(title = "错题暂时不能练习") {
                    Text(text = "错题本里的单词缺少中文释义，先去复习或词典里补全后再来。", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { practicing = false }, modifier = Modifier.fillMaxWidth()) { Text("返回错题列表") }
                }
            }

            sorted.isEmpty() -> SectionCard(title = "错题本是空的") {
                Text(
                    text = "复习选「忘记」、拼写答错、学习路径 / 听力答错时，单词会自动收进这里。连续答对 2 次就会移出错题本。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
            }

            else -> {
                // ---------- 错题总结汇总 ----------
                SectionCard(title = "📊 错题总结") {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
                        SummaryCell("错题数", "${summary.total}", Modifier.weight(1f))
                        SummaryCell("累计错误", "${summary.totalWrong} 次", Modifier.weight(1f))
                        SummaryCell("待巩固", "${summary.pending}", Modifier.weight(1f))
                    }
                    Text(text = "来源分布", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (summary.bySource.isEmpty()) "—" else summary.bySource.joinToString(" · ") { "${it.first} ${it.second}" },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (summary.top.isNotEmpty()) {
                        Text(text = "最容易错的词", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        summary.top.forEach { t: MistakeEntry ->
                            Text(
                                text = "• ${t.word} — 错 ${t.wrongCount} 次（${t.trans.ifBlank { "暂无释义" }}）",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DuoRed,
                            )
                        }
                    }
                }

                PushButton(
                    text = if (quiz.isEmpty()) "暂无可练习的错题" else "▶️ 综合练习错题（${quiz.size} 题：选意思 / 听力 / 拼写）",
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

                OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) { Text("清空错题本", color = DuoRed) }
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

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier = Modifier) {
    val spacing = LocalLeXueSpacing.current
    ElevatedCard(modifier = modifier, shape = MaterialTheme.shapes.medium) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = spacing.sm, horizontal = spacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = DuoBlue, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
