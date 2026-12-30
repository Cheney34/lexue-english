package com.wordpalace.app.feature.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoPurple
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.sound.FeedbackSounds
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.Card
import com.wordpalace.app.core.mistake.MistakeStore
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.components.LeXueProgressBar
import com.wordpalace.app.ui.components.PushButton
import kotlinx.coroutines.launch

/**
 * 拼写练习：看中文释义拼英文单词。
 * 拼对 → 记为「记得」（grade=2，+10 XP，进入下一复习间隔）；拼错 → 记为「忘记」（grade=0，10 分钟后再复习）。
 */
@Composable
fun SpellScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()

    var round by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var queue by remember { mutableStateOf<List<Card>>(emptyList()) }
    var idx by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(false) }
    var isCorrect by remember { mutableStateOf(false) }
    var correctCount by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(round) {
        loading = true
        // 2.7：即使今天没有学新词 / 没有到期卡，专项练习也能用：先取复习队列，空了用全部生词，再空用当前词书
        val q = StudyStore.buildReviewQueue().take(30).toMutableList()
        if (q.isEmpty()) q.addAll(StudyStore.cards.value.sortedBy { it.due }.take(30))
        if (q.isEmpty()) {
            val s = StudyStore.settings.value
            StudyStore.bank?.bookEntries(s.bookId)?.take(30)?.forEach { e ->
                q.add(
                    Card(
                        id = "bank:" + e.word.lowercase(),
                        word = e.word,
                        phonetic = e.phonetic,
                        trans = e.trans,
                        source = "book",
                        bookId = s.bookId,
                    )
                )
            }
        }
        queue = q
        idx = 0
        input = ""
        checked = false
        isCorrect = false
        correctCount = 0
        finished = false
        busy = false
        loading = false
    }

    fun next() {
        if (idx + 1 >= queue.size) {
            finished = true
        } else {
            idx += 1
            input = ""
            checked = false
            isCorrect = false
            busy = false
        }
    }

    fun submit() {
        if (checked || busy) return
        val card = queue.getOrNull(idx) ?: return
        val ok = input.trim().equals(card.word.trim(), ignoreCase = true)
        val isBank = card.id.startsWith("bank:")
        isCorrect = ok
        checked = true
        if (ok) FeedbackSounds.playCorrect(context) else FeedbackSounds.playWrong(context)
        if (ok) MistakeStore.recordCorrect(card.word) else MistakeStore.recordWrong(card.word, card.trans, card.phonetic, "拼写")
        if (ok) correctCount += 1
        busy = true
        scope.launch {
            // 词书兜底词不在生词本里，只做练习不写复习调度
            if (!isBank) StudyStore.recordAnswer(card.id, if (ok) 2 else 0)
            busy = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "拼写练习", style = MaterialTheme.typography.headlineSmall)
        }

        when {
            loading -> Box(modifier = Modifier.fillMaxWidth().padding(spacing.xxl), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            queue.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                Text(text = "暂时没有可练习的单词", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "当前词书也没有可用单词，请先在「我的 → 词书」切换或导入词书。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
            }

            finished -> ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Text(text = "🎉", style = MaterialTheme.typography.headlineMedium)
                    Text(text = "本组拼写完成", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "共 ${queue.size} 题 · 拼对 $correctCount 题",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PushButton(
                        text = "再来一组",
                        onClick = { round += 1 },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DuoGreen,
                        shadowColor = DuoGreenShadow,
                    )
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
                }
            }

            else -> {
                val card = queue.getOrNull(idx)
                if (card != null) {
                    Text(
                        text = "第 ${idx + 1} / ${queue.size} 题",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LeXueProgressBar(
                        progress = (idx + 1).toFloat() / queue.size.toFloat(),
                        color = DuoPurple,
                    )
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = "看中文释义，拼出英文单词",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = card.trans.ifEmpty { "（暂无释义，可听发音判断）" },
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                            )
                            if (card.phonetic.isNotEmpty()) {
                                Text(
                                    text = "[${card.phonetic}]",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "共 ${card.word.length} 个字母" + if (checked) " · 首字母 ${card.word.first().uppercase()}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = { speaker.speak(card.word) }) { Text("🔊 听发音") }
                        }
                    }

                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (!checked) input = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !checked,
                        placeholder = { Text("输入英文拼写") },
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                    )

                    if (!checked) {
                        PushButton(
                            text = "检查拼写",
                            onClick = { submit() },
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = DuoGreen,
                            shadowColor = DuoGreenShadow,
                            enabled = input.isNotBlank() && !busy,
                        )
                    } else {
                        val bankWord = card.id.startsWith("bank:")
                        if (isCorrect) {
                            Text(
                                text = if (bankWord) "✅ 拼写正确！" else "✅ 拼写正确！+10 XP",
                                style = MaterialTheme.typography.titleMedium,
                                color = DuoGreen,
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            Text(
                                text = "❌ 正确拼写：${card.word}",
                                style = MaterialTheme.typography.titleMedium,
                                color = DuoRed,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (bankWord) "记住正确拼写，下一题继续。" else "已记为「忘记」，10 分钟后会再出现。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        PushButton(
                            text = if (idx + 1 >= queue.size) "查看结果" else "下一个",
                            onClick = { next() },
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = DuoGreen,
                            shadowColor = DuoGreenShadow,
                        )
                    }
                }
            }
        }
    }
}