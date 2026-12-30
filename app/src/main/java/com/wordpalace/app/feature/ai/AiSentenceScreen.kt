package com.wordpalace.app.feature.ai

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
import androidx.compose.material3.ElevatedCard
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

/**
 * AI 造句批改（读写评练习）：选一个单词 → 写英文句子 → 个人 AI API 批改。
 * 返回 JSON：score / corrected / comment / tips；未配置 API 时引导去配置。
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

    fun pickWord(): String {
        val all = cards
        if (all.isNotEmpty()) return all.random().word
        val entries = bank?.bookEntries(settings.bookId)?.take(200)?.map { it.word } ?: emptyList()
        return entries.randomOrNull() ?: "apple"
    }

    var word by remember { mutableStateOf("") }
    var sentence by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<SentenceFeedback?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(ready, cards.size) {
        if (word.isEmpty() && (cards.isNotEmpty() || ready)) word = pickWord()
    }

    fun submit() {
        if (loading || sentence.isBlank() || word.isBlank()) return
        loading = true
        error = null
        feedback = null
        scope.launch {
            val res = AiClient.chat(
                config = config,
                messages = listOf(
                    AiClient.Message("system", AiGrading.SYSTEM_TEACHER),
                    AiClient.Message("user", AiGrading.sentencePrompt(word, sentence.trim())),
                ),
                maxTokens = 500,
                temperature = 0.3,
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
                    text = "造句批改会把单词和你写的句子发送到你配置的 OpenAI 兼容接口（/chat/completions）进行评分与改写。\n\n尚未填写 API Key，配置后即可使用。",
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

        SectionCard(title = "造句题目") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = "用下面的单词写一个英文句子",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(text = word, style = MaterialTheme.typography.headlineMedium)
                val entry = remember(word, ready) { bank?.lookup(word) ?: bank?.lemma(word) }
                if (!entry?.phonetic.isNullOrEmpty()) {
                    Text(
                        text = "[${entry?.phonetic}] ${entry?.trans.orEmpty()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(onClick = {
                word = pickWord()
                sentence = ""
                feedback = null
                error = null
            }) { Text("换一个词") }
        }

        OutlinedTextField(
            value = sentence,
            onValueChange = { sentence = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("你的英文句子") },
            placeholder = { Text("Write a sentence with \"$word\" …") },
            minLines = 3,
            shape = MaterialTheme.shapes.large,
        )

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
                    if (fb.corrected.isNotBlank()) {
                        Text(text = "参考改写", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = fb.corrected, style = MaterialTheme.typography.bodyLarge)
                    }
                    if (fb.comment.isNotBlank()) {
                        Text(text = "点评", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = fb.comment, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (fb.tips.isNotEmpty()) {
                        Text(text = "建议", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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