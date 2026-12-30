package com.wordpalace.app.feature.reading

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.reading.ReadingStore
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.ui.components.PillBadge
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/** 分级短文详情（2.4 原生）：正文分段 / 关键词点查词典 / 收藏 / 朗读 / AI 翻译 */
@Composable
fun ArticleScreen(
    articleId: String,
    onBack: () -> Unit,
    onOpenWord: (String) -> Unit,
    onOpenAiSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    val articles by ReadingStore.articles.collectAsStateWithLifecycle()
    val readIds by ReadingStore.readIds.collectAsStateWithLifecycle()
    val starIds by ReadingStore.starIds.collectAsStateWithLifecycle()
    val article = articles.firstOrNull { it.id == articleId }
    val aiConfig by AiConfigStore.config.collectAsStateWithLifecycle()

    var aiLoading by remember { mutableStateOf(false) }
    var aiText by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(articleId) {
        if (article != null) {
            ReadingStore.markRead(article.id)
        }
    }

    fun runTranslate() {
        val a = article ?: return
        if (aiLoading) return
        val cfg = AiConfigStore.config.value
        if (!cfg.isConfigured) {
            aiError = "尚未配置 AI API"
            return
        }
        aiLoading = true
        aiError = null
        aiText = null
        scope.launch {
            val res = AiClient.chat(
                config = cfg,
                messages = listOf(
                    AiClient.Message("system", AiGrading.SYSTEM_TEACHER),
                    AiClient.Message("user", AiGrading.translationPrompt("${a.title}\n\n" + a.body.joinToString("\n\n"))),
                ),
                maxTokens = 1600,
                temperature = 0.3,
            )
            res.fold(
                onSuccess = { aiText = it },
                onFailure = { aiError = it.message ?: "AI 翻译失败" },
            )
            aiLoading = false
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
            Text(text = "分级短文", style = MaterialTheme.typography.headlineSmall)
        }

        if (article == null) {
            Text(text = "短文不存在或未加载。", style = MaterialTheme.typography.bodyMedium)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                PillBadge(text = "Lv.${article.level}")
                PillBadge(text = article.topic)
                if (article.id in readIds) PillBadge(text = "已读")
            }
            Text(text = article.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(text = article.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                OutlinedButton(onClick = { scope.launch { ReadingStore.toggleStar(article.id) } }) {
                    Text(if (article.id in starIds) "★ 已收藏" else "☆ 收藏")
                }
                OutlinedButton(onClick = { speaker.speak(article.body.firstOrNull() ?: article.title) }) {
                    Text("🔊 朗读首段")
                }
            }

            if (article.keywords.isNotEmpty()) {
                Text(text = "关键词（点一下查词典）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    article.keywords.forEach { k ->
                        Surface(
                            onClick = { onOpenWord(k.w) },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = "${k.w} · ${k.t}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    article.body.forEach { para ->
                        Text(text = para, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            SectionCard(title = "翻译对照") {
                val freeSource = article?.let { "${it.title}\n\n" + it.body.joinToString("\n\n") }.orEmpty()
                FreeTranslateBlock(sourceText = freeSource)

                if (!aiConfig.isConfigured) {
                    Text(
                        text = "也可以配置个人 AI API，用 AI 翻译成更自然的中文对照阅读。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth()) {
                        Text("去配置 AI API")
                    }
                } else {
                    PushButton(
                        text = if (aiLoading) "AI 翻译中…" else "🤖 翻译成中文",
                        onClick = { runTranslate() },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DuoBlue,
                        shadowColor = DuoBlueShadow,
                        enabled = !aiLoading,
                        height = 46.dp,
                    )
                    aiError?.let {
                        Text(text = "⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    aiText?.let {
                        Text(text = "中文翻译", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}