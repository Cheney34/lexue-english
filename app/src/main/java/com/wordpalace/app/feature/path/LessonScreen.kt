package com.wordpalace.app.feature.path

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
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

/**
 * 多邻国风格关卡课程（2.7）：按学习路径的第 index 课出 8 道四选一题（英→中 / 中→英交替），
 * 每题即时反馈（正确「叮」/ 错误提示音 + 底部横幅），显示连对；完成后记录路径进度与 XP。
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
    val bank = if (ready) StudyStore.bank else null

    val quiz: List<QuizQuestion> = remember(ready, settings.bookId, lessonIndex) {
        val b = (if (ready) StudyStore.bank else null) ?: return@remember emptyList()
        val all = b.bookEntries(settings.bookId)
        val lessons = PathLogic.lessons(all.map { it.word })
        val lesson = lessons.getOrNull(lessonIndex) ?: return@remember emptyList()
        val entries = lesson.words.mapNotNull { w -> all.firstOrNull { it.word == w } }
        val extra = all.filter { it.word !in lesson.words }.shuffled(kotlin.random.Random(lessonIndex * 31 + 7)).take(24)
        LessonQuiz.build(entries, extra, seed = lessonIndex * 7919L + 13L)
    }

    var idx by remember(lessonIndex) { mutableIntStateOf(0) }
    var selected by remember(lessonIndex) { mutableStateOf<String?>(null) }
    var answered by remember(lessonIndex) { mutableStateOf(false) }
    var xpEarned by remember(lessonIndex) { mutableIntStateOf(0) }
    var combo by remember(lessonIndex) { mutableIntStateOf(0) }
    var maxCombo by remember(lessonIndex) { mutableIntStateOf(0) }
    var finished by remember(lessonIndex) { mutableStateOf(false) }
    var cardIds by remember(lessonIndex) { mutableStateOf<Map<String, String>>(emptyMap()) }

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

    fun choose(option: String, q: QuizQuestion) {
        if (answered) return
        answered = true
        selected = option
        val correct = option == q.answer
        if (correct) {
            FeedbackSounds.playCorrect(context)
            combo += 1
            if (combo > maxCombo) maxCombo = combo
            xpEarned += 10
        } else {
            FeedbackSounds.playWrong(context)
            combo = 0
        }
        val id = cardIds[q.word]
        if (id != null) {
            scope.launch { StudyStore.recordAnswer(id, if (correct) 2 else 0) }
        }
    }

    fun next() {
        if (!answered) return
        if (idx + 1 >= quiz.size) {
            PathStore.complete(settings.bookId, lessonIndex)
            finished = true
        } else {
            idx += 1
            selected = null
            answered = false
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "退出课程")
            }
            if (!finished && quiz.isNotEmpty()) {
                LeXueProgressBar(
                    progress = (idx + if (answered) 1 else 0).toFloat() / quiz.size.toFloat(),
                    color = DuoGreen,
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
                Text(text = "学习路径 · 第 ${lessonIndex + 1} 课", style = MaterialTheme.typography.titleMedium)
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

            finished -> SectionCard(title = "课程完成") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(text = "🎉", style = MaterialTheme.typography.headlineMedium)
                    Text(text = "完成第 ${lessonIndex + 1} 课！", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "答对 ${quiz.size} 题 · +$xpEarned XP · 最高连对 $maxCombo 题",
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

            quiz.isNotEmpty() -> {
                val q = quiz[idx]
                if (combo >= 2) {
                    Text(
                        text = "🔥 连对 $combo 题！",
                        style = MaterialTheme.typography.labelLarge,
                        color = DuoGold,
                        fontWeight = FontWeight.Bold,
                    )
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
                        if (q.kind == QuizKind.ZH) {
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
                        } else {
                            Text(
                                text = "选择正确的英文单词",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(text = q.trans, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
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
                            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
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
                        colors = androidx.compose.material3.CardDefaults.elevatedCardColors(
                            containerColor = if (correct) DuoGreen.copy(alpha = 0.18f) else DuoRed.copy(alpha = 0.16f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = if (correct) "✅ 太棒了！+10 XP" else "❌ 正确答案：${q.answer}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (correct) DuoGreen else DuoRed,
                            )
                            if (!correct && q.kind == QuizKind.EN && q.trans.isNotBlank()) {
                                Text(text = "释义：${q.trans}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            PushButton(
                                text = if (idx + 1 >= quiz.size) "完成课程" else "继续",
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
                        text = "选一个答案，立即知道对错",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
