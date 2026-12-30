package com.wordpalace.app.feature.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.ai.AiClient
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.ai.AiGrading
import com.wordpalace.app.core.ai.SentenceFeedback
import com.wordpalace.app.core.ai.SentenceTask
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

private val SCENES = listOf(
    "在餐厅点餐", "在图书馆学习", "大学开学第一天", "周末计划", "网购遇到问题", "向朋友道歉",
    "谈论天气", "面试自我介绍", "旅行问路", "在健身房锻炼", "看医生", "保护环境",
)

/**
 * AI 造句批改（2.7 多样化）：
 * 4 种题型：单词造句 / 情景造句 / 双词造句 / 看中文释义写英文；
 * 批改返回：分数 + 亮点 + 关键语法/搭配 + 参考改写 + 更地道/进阶表达 + 点评 + 建议。
 * 词库来源：已学生词优先，没有学词时自动用当前词书的单词（不依赖今天是否学新词）。
 */
@Composable
fun AiSentenceScreen(
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val scope = rememberCoroutineScope()
    val config by AiConfigStore.config.collectAsStateWithLifecycle()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val bank = if (ready) StudyStore.bank else null

    fun pool(): List<String> {
        val learned = cards.map { it.word }
        if (learned.isNotEmpty()) return learned
        return bank?.bookEntries(settings.bookId)?.map { it.word }?.take(300) ?: emptyList()
    }

    fun pickWord(avoid: String? = null): String {
        val all = pool()
        if (all.isEmpty()) return ""
        val candidates = all.filter { !it.equals(avoid, ignoreCase = true) }
        return (if (candidates.isNotEmpty()) candidates else all).random()
    }

    fun meaningOf(w: String): String {
        val fromBank = bank?.lookup(w)?.trans ?: bank?.lemma(w)?.trans
        if (!fromBank.isNullOrBlank()) return fromBank
        return cards.firstOrNull { it.word.equals(w, ignoreCase = true) }?.trans.orEmpty()
    }

    var task by remember { mutableStateOf(SentenceTask.WORD) }
    var word by remember { mutableStateOf("") }
    var secondWord by remember { mutableStateOf("") }
    var scene by remember { mutableStateOf(SCENES.first()) }
    var meaningText by remember { mutableStateOf("") }
    var sentence by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<SentenceFeedback?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun newQuestion(nextTask: String = task) {
        val w = pickWord()
        val w2 = pickWord(avoid = w)
        var sc = SCENES.random()
        if (nextTask == SentenceTask.SCENARIO && sc == scene) sc = SCENES[(SCENES.indexOf(scene) + 1) % SCENES.size]
        word = w
        secondWord = w2
        scene = sc
        meaningText = meaningOf(w)
        sentence = ""
        feedback = null
        error = null
    }

    LaunchedEffect(ready, cards.size) {
        if (word.isEmpty() && (ready || cards.isNotEmpty())) newQuestion()
    }

    fun submit() {
        if (loading || sentence.isBlank() || word.isBlank()) return
        loading = true
        error = null
        feedback = null
        val prompt = when (task) {
            SentenceTask.SCENARIO -> AiGrading.scenarioPrompt(word, scene, sentence.trim())
            SentenceTask.TWO_WORDS -> AiGrading.twoWordPrompt(word, secondWord, sentence.trim())
            SentenceTask.MEANING -> AiGrading.meaningPrompt(word, meaningText.ifBlank { meaningOf(word) }, sentence.trim())
            else -> AiGrading.sentencePrompt(word, sentence.trim())
        }
        scope.launch {
            val res = AiClient.chat(
                config = config,
                messages = listOf(
                    AiClient.Message("system", AiGrading.SYSTEM_TEACHER),
                    AiClient.Message("user", prompt),
                ),
                maxTokens = 700,
                temperature = 0.4,
            )
            res.fold(
                onSuccess = { feedback = AiGrading.parseFeedback(it) },
                onFailure = { error = it.message ?: "批改失败" },
            )
            loading = false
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
            Text(text = "AI 造句批改", style = MaterialTheme.typography.headlineSmall)
        }

        if (!config.isConfigured) {
            SectionCard(title = "先接入你自己的 AI API") {
                Text(
                    text = "造句批改会把题目和你写的句子发送到你配置的 OpenAI 兼容接口（/chat/completions）进行评分、改写和进阶润色。\n\n尚未填写 API Key，配置后即可使用。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PushButton(
                    text = "去配置 AI API",
                    onClick = onOpenAiSettings,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DuoBlue,
                    shadowColor = DuoBlueShadow,
                )
            }
            return@Column
        }

        // ---------- 题型 ----------
        SectionCard(title = "选择题型") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    listOf(SentenceTask.WORD, SentenceTask.SCENARIO).forEach { t ->
                        FilterChip(
                            selected = task == t,
                            onClick = { if (task != t) { task = t; newQuestion(t) } },
                            label = { Text(SentenceTask.label(t)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    listOf(SentenceTask.TWO_WORDS, SentenceTask.MEANING).forEach { t ->
                        FilterChip(
                            selected = task == t,
                            onClick = { if (task != t) { task = t; newQuestion(t) } },
                            label = { Text(SentenceTask.label(t)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(
                    text = when (task) {
                        SentenceTask.SCENARIO -> "给定一个生活场景，用目标单词写一句符合场景的话"
                        SentenceTask.TWO_WORDS -> "把两个单词写进同一句连贯、有逻辑的英文句子里"
                        SentenceTask.MEANING -> "只看中文释义，凭记忆写出包含对应英文单词的句子"
                        else -> "用一个单词自由造句，AI 帮你批改、润色并给进阶表达"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---------- 题目 ----------
        SectionCard(title = "造句题目") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                when (task) {
                    SentenceTask.SCENARIO -> {
                        Text("场景：$scene", style = MaterialTheme.typography.titleMedium, color = DuoBlue, fontWeight = FontWeight.Bold)
                        Text("用下面的单词写一句该场景下会说的话", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = word, style = MaterialTheme.typography.headlineMedium)
                        val entry = remember(word, ready) { bank?.lookup(word) ?: bank?.lemma(word) }
                        if (!entry?.phonetic.isNullOrEmpty() || !entry?.trans.isNullOrEmpty()) {
                            Text(
                                text = listOfNotNull(entry?.phonetic?.let { "[$it]" }, entry?.trans?.takeIf { it.isNotBlank() }).joinToString(" "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    SentenceTask.TWO_WORDS -> {
                        Text("用下面两个单词写一个连贯的英文句子", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                            Text(text = word, style = MaterialTheme.typography.headlineMedium)
                            Text(text = "＋", style = MaterialTheme.typography.titleLarge, color = DuoBlue)
                            Text(text = secondWord, style = MaterialTheme.typography.headlineMedium)
                        }
                        val e1 = remember(word, ready) { bank?.lookup(word) ?: bank?.lemma(word) }
                        val e2 = remember(secondWord, ready) { bank?.lookup(secondWord) ?: bank?.lemma(secondWord) }
                        val meaning = listOfNotNull(
                            e1?.trans?.takeIf { it.isNotBlank() }?.let { "$word：$it" },
                            e2?.trans?.takeIf { it.isNotBlank() }?.let { "$secondWord：$it" },
                        ).joinToString("；")
                        if (meaning.isNotEmpty()) {
                            Text(text = meaning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SentenceTask.MEANING -> {
                        Text("看中文释义，写出包含对应英文单词的句子", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = meaningText.ifBlank { "（暂无释义，换一题试试）" },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (word.isNotEmpty()) {
                            val showAnswer = feedback != null
                            Text(
                                text = if (showAnswer) "目标单词：$word" else "提示：首字母 ${word.first().uppercase()} · 共 ${word.length} 个字母",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (showAnswer) DuoGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    else -> {
                        Text("用下面的单词写一个英文句子", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = word, style = MaterialTheme.typography.headlineMedium)
                        val entry = remember(word, ready) { bank?.lookup(word) ?: bank?.lemma(word) }
                        if (!entry?.phonetic.isNullOrEmpty() || !entry?.trans.isNullOrEmpty()) {
                            Text(
                                text = listOfNotNull(entry?.phonetic?.let { "[$it]" }, entry?.trans?.takeIf { it.isNotBlank() }).joinToString(" "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            OutlinedButton(onClick = { newQuestion() }) { Text("换一题") }
        }

        val placeholder = when (task) {
            SentenceTask.SCENARIO -> "Write a sentence for \"$scene\" with \"$word\" …"
            SentenceTask.TWO_WORDS -> "Write one sentence with \"$word\" and \"$secondWord\" …"
            SentenceTask.MEANING -> "Write a sentence with a word meaning \"${meaningText.take(24)}\" …"
            else -> "Write a sentence with \"$word\" …"
        }
        OutlinedTextField(
            value = sentence,
            onValueChange = { sentence = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("你的英文句子") },
            placeholder = { Text(placeholder) },
            minLines = 3,
            shape = MaterialTheme.shapes.large,
        )

        // ---------- 批改结果 ----------
        feedback?.let { fb ->
            val scoreColor = when {
                fb.score >= 90 -> DuoGreen
                fb.score >= 75 -> DuoBlue
                fb.score >= 60 -> DuoGold
                else -> DuoRed
            }
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = if (fb.score > 0) "${fb.score}" else "—",
                            style = MaterialTheme.typography.headlineMedium,
                            color = scoreColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (fb.score > 0) " 分 · ${fb.verdict}" else " 暂无评分 · ${fb.verdict}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    if (fb.highlights.isNotEmpty()) {
                        Text(text = "✨ 亮点", style = MaterialTheme.typography.labelMedium, color = DuoGreen, fontWeight = FontWeight.SemiBold)
                        fb.highlights.forEach { h ->
                            Text(text = "• $h", style = MaterialTheme.typography.bodyMedium, color = DuoGreen)
                        }
                    }
                    if (fb.grammar.isNotBlank()) {
                        Text(text = "📌 语法 / 搭配", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        Text(text = fb.grammar, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (fb.corrected.isNotBlank()) {
                        Text(text = "参考改写", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        Text(text = fb.corrected, style = MaterialTheme.typography.bodyLarge)
                    }
                    if (fb.alternatives.isNotEmpty()) {
                        Text(text = "🚀 更地道 / 进阶表达", style = MaterialTheme.typography.labelMedium, color = DuoBlue, fontWeight = FontWeight.SemiBold)
                        fb.alternatives.forEach { alt ->
                            Text(text = "▸ $alt", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (fb.comment.isNotBlank()) {
                        Text(text = "点评", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        Text(text = fb.comment, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (fb.tips.isNotEmpty()) {
                        Text(text = "建议", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        fb.tips.forEach { tip ->
                            Text(text = "• $tip", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        error?.let {
            Text(
                text = "⚠ $it",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        PushButton(
            text = when {
                loading -> "AI 批改中…"
                feedback != null -> "重新批改"
                else -> "AI 批改"
            },
            onClick = { submit() },
            modifier = Modifier.fillMaxWidth(),
            containerColor = DuoBlue,
            shadowColor = DuoBlueShadow,
            enabled = sentence.isNotBlank() && word.isNotBlank() && !loading,
        )
    }
}
