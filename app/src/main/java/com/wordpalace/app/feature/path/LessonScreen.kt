package com.wordpalace.app.feature.path

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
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
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.mistake.MistakeStore
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.LessonQuiz
import com.wordpalace.app.core.study.PathLogic
import com.wordpalace.app.core.study.PathStore
import com.wordpalace.app.core.study.QuizKind
import com.wordpalace.app.core.study.QuizQuestion
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.components.LeXueProgressBar
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch
import kotlin.math.ceil

/**
 * 多邻国风格关卡课程（2.8）：
 * - 普通课：8 题四选一（英→中 / 中→英 / 听力交替），即时反馈 + 连对计数 + XP
 * - Boss 关（每单元第 5 课）：从整个单元抽 12 题（含听力），答对率 ≥ 80% 才算通过，未通过可重试
 * - 错题自动进入错题本，答对则累积连对（连续答对 2 次移出）
 */
@Composable
fun LessonScreen(
    lessonIndex: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val boss = PathLogic.isBoss(lessonIndex)

    var attempt by remember(lessonIndex) { mutableIntStateOf(0) }
    var idx by remember(lessonIndex) { mutableIntStateOf(0) }
    var selected by remember(lessonIndex) { mutableStateOf<String?>(null) }
    var answered by remember(lessonIndex) { mutableStateOf(false) }
    var xpEarned by remember(lessonIndex) { mutableIntStateOf(0) }
    var combo by remember(lessonIndex) { mutableIntStateOf(0) }
    var maxCombo by remember(lessonIndex) { mutableIntStateOf(0) }
    var correctCount by remember(lessonIndex) { mutableIntStateOf(0) }
    var finished by remember(lessonIndex) { mutableStateOf(false) }
    var failed by remember(lessonIndex) { mutableStateOf(false) }
    var cardIds by remember(lessonIndex) { mutableStateOf<Map<String, String>>(emptyMap()) }

    val unitNumber = lessonIndex / PathLogic.LESSONS_PER_UNIT + 1
    val quiz: List<QuizQuestion> = remember(ready, settings.bookId, lessonIndex, attempt) {
        val b = (if (ready) StudyStore.bank else null) ?: return@remember emptyList()
        val all = b.bookEntries(settings.bookId)
        val lessons = PathLogic.lessons(all.map { it.word })
        val lesson = lessons.getOrNull(lessonIndex) ?: return@remember emptyList()
        val seed = lessonIndex * 7919L + 13L + attempt * 101L
        if (boss) {
            val unitWords = lessons.filter { it.unit == lesson.unit }.flatMap { it.words }.toSet()
            val unitEntries = all.filter { it.word in unitWords }
            val extra = all.filter { it.word !in unitWords }.shuffled(kotlin.random.Random(lessonIndex * 31 + 7 + attempt)).take(24)
            LessonQuiz.buildBoss(unitEntries, extra, count = 12, seed = seed)
        } else {
            val entries = lesson.words.mapNotNull { w -> all.firstOrNull { it.word == w } }
            val extra = all.filter { it.word !in lesson.words }.shuffled(kotlin.random.Random(lessonIndex * 31 + 7 + attempt)).take(24)
            LessonQuiz.build(entries, extra, seed = seed)
        }
    }
    val passNeed = if (boss) ceil(quiz.size * 0.8).toInt() else 0

    // 进入课程时为这节课的单词建卡（已有则只补全音标/释义），答完题才能记录复习调度与 XP
    LaunchedEffect(quiz, settings.bookId) {
        if (quiz.isEmpty()) return@LaunchedEffect
        val map = HashMap<String, String>()
        for (q in quiz) {
            val c = StudyStore.addWord(q.word, source = "book")
            if (c != null) map[q.word] = c.id
        }
        cardIds = map
    }

    // 听力题出现时自动播放单词发音（可点「再听一遍」）
    val currentQ = quiz.getOrNull(idx)
    LaunchedEffect(idx, quiz, finished, failed) {
        if (!finished && !failed && currentQ != null && currentQ.kind == QuizKind.LISTEN) {
            speaker.speak(currentQ.word)
        }
    }

    fun choose(option: String, q: QuizQuestion) {
        if (answered) return
        answered = true
        selected = option
        val correct = option == q.answer
        if (correct) {
            FeedbackSounds.playCorrect(context)
            combo += 1
            if (combo > maxCombo) maxCombo = combo
            correctCount += 1
            xpEarned += 10
            MistakeStore.recordCorrect(q.word)
        } else {
            FeedbackSounds.playWrong(context)
            combo = 0
            MistakeStore.recordWrong(q.word, q.trans, q.phonetic, if (boss) "Boss 关" else "学习路径")
        }
        val id = cardIds[q.word]
        if (id != null) {
            scope.launch { StudyStore.recordAnswer(id, if (correct) 2 else 0) }
        }
    }

    fun next() {
        if (!answered) return
        if (idx + 1 >= quiz.size) {
            if (boss && correctCount < passNeed) {
                failed = true
            } else {
                PathStore.complete(settings.bookId, lessonIndex)
                finished = true
            }
        } else {
            idx += 1
            selected = null
            answered = false
        }
    }

    fun retry() {
        attempt += 1
        idx = 0
        selected = null
        answered = false
        xpEarned = 0
        combo = 0
        maxCombo = 0
        correctCount = 0
        finished = false
        failed = false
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "退出课程")
            }
            if (!finished && !failed && quiz.isNotEmpty()) {
                LeXueProgressBar(
                    progress = (idx + if (answered) 1 else 0).toFloat() / quiz.size.toFloat(),
                    color = if (boss) DuoGold else DuoGreen,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "⚡ $xpEarned",
                    style = MaterialTheme.typography.labelLarge,
                    color = DuoBlue,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = spacing.sm),
                )
            } else {
                Text(
                    text = if (boss) "👑 Boss 关 · 单元 $unitNumber" else "学习路径 · 第 ${lessonIndex + 1} 课",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        when {
            ready && quiz.isEmpty() -> {
                Text(text = "这节课的单词还没有准备好，请检查词书是否已加载。", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
            }

            !ready -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                CircularProgressIndicator(modifier = Modifier.height(22.dp))
                Text(text = "正在装载词库…", style = MaterialTheme.typography.bodyMedium)
            }

            failed -> SectionCard(title = "Boss 关挑战失败") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(text = "💥", style = MaterialTheme.typography.headlineMedium)
                    Text(text = "差一点就过关了！", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "答对 $correctCount / ${quiz.size} 题 · Boss 关需要至少 $passNeed 题（80%）· +$xpEarned XP 已保留",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    PushButton(
                        text = "🔁 再挑战一次",
                        onClick = { retry() },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DuoGold,
                        shadowColor = DuoGold.copy(alpha = 0.55f),
                    )
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回学习路径") }
                }
            }

            finished -> SectionCard(title = if (boss) "Boss 关通过" else "课程完成") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(text = if (boss) "👑" else "🎉", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = if (boss) "Boss 关通过！第 ${lessonIndex + 1} 课完成" else "完成第 ${lessonIndex + 1} 课！",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "答对 $correctCount / ${quiz.size} 题 · +$xpEarned XP · 最高连对 $maxCombo 题",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PushButton(
                        text = "继续",
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DuoGreen,
                        shadowColor = DuoGreenShadow,
                    )
                }
            }

            quiz.isNotEmpty() && currentQ != null -> {
                val q = currentQ
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (boss) {
                        Text(
                            text = "👑 目标：答对 $passNeed / ${quiz.size} 题",
                            style = MaterialTheme.typography.labelMedium,
                            color = DuoGold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (combo >= 2) {
                        Text(
                            text = "🔥 连对 $combo 题！",
                            style = MaterialTheme.typography.labelLarge,
                            color = DuoGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    text = "第 ${idx + 1} / ${quiz.size} 题",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        when (q.kind) {
                            QuizKind.LISTEN -> {
                                Text(
                                    text = "🎧 听发音，选择正确的中文意思",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(text = "🔊", style = MaterialTheme.typography.headlineMedium)
                                TextButton(onClick = { speaker.speak(q.word) }) { Text("🔁 再听一遍") }
                                if (answered) {
                                    Text(
                                        text = "单词：${q.word}" + if (q.phonetic.isNotBlank()) " [${q.phonetic}]" else "",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            QuizKind.ZH -> {
                                Text(
                                    text = "选择正确的中文意思",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(text = q.word, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                if (q.phonetic.isNotBlank()) {
                                    Text(text = "[${q.phonetic}]", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { speaker.speak(q.word) }) { Text("🔊 听发音") }
                            }

                            QuizKind.EN -> {
                                Text(
                                    text = "选择正确的英文单词",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(text = q.trans, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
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
                                text = if (correct) "✅ 太棒了！+10 XP" else "❌ 正确答案：${q.answer}" + if (q.kind == QuizKind.LISTEN) "（${q.word}）" else "",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (correct) DuoGreen else DuoRed,
                            )
                            if (!correct && q.kind == QuizKind.EN && q.trans.isNotBlank()) {
                                Text(text = "释义：${q.trans}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            PushButton(
                                text = when {
                                    idx + 1 < quiz.size -> "继续"
                                    boss -> "结算 Boss 关"
                                    else -> "完成课程"
                                },
                                onClick = { next() },
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (correct) DuoGreen else DuoRed,
                                shadowColor = if (correct) DuoGreenShadow else DuoRed.copy(alpha = 0.6f),
                                height = 46.dp,
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (q.kind == QuizKind.LISTEN) "听清了再选，选完立即知道对错" else "选一个答案，立即知道对错",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
