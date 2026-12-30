package com.wordpalace.app.feature.reading

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.ai.AiClient
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.ai.AiGrading
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.reading.ExtractedArticle
import com.wordpalace.app.core.reading.FeedRepository
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/**
 * 应用内阅读器（2.5）：拉取 RSS 条目对应的原文网页，提取正文后直接在 App 内阅读；
 * 提取失败（动态渲染页面等）时给出原因，并可随时用浏览器打开原文兜底。
 */
@Composable
fun WebReaderScreen(
    url: String,
    index: Int,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val item = remember(url, index) { FeedRepository.cached(url)?.getOrNull(index) }
    val link = item?.link.orEmpty()
    val aiConfig by AiConfigStore.config.collectAsStateWithLifecycle()

    var retry by remember(link) { mutableIntStateOf(0) }
    var loading by remember(link) { mutableStateOf(true) }
    var error by remember(link) { mutableStateOf<String?>(null) }
    var article by remember(link) { mutableStateOf<ExtractedArticle?>(null) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiText by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(link, retry) {
        if (link.isBlank()) {
            loading = false
            error = "缺少原文链接"
            return@LaunchedEffect
        }
        loading = true
        error = null
        val res = FeedRepository.fetchArticle(link)
        loading = false
        res.fold(
            onSuccess = { article = it },
            onFailure = { error = it.message ?: "原文加载失败" },
        )
    }

    fun openInBrowser() {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(link)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        } catch (_: Exception) {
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
        val source = a.text.take(4000)
        scope.launch {
            val res = AiClient.chat(
                config = cfg,
                messages = listOf(
                    AiClient.Message("system", AiGrading.SYSTEM_TEACHER),
                    AiClient.Message("user", AiGrading.translationPrompt(source)),
                ),
                maxTokens = 2000,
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
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "应用内阅读", style = MaterialTheme.typography.headlineSmall)
                val host = remember(link) {
                    try {
                        Uri.parse(link).host.orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                }
                if (host.isNotEmpty()) {
                    Text(text = host, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        when {
            loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(text = "正在抓取原文并提取正文…", style = MaterialTheme.typography.bodyMedium)
            }

            error != null -> Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                Text(text = "⚠ $error", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Text(
                    text = "有些网站正文由 JavaScript 动态加载或设有付费墙，App 内无法直接提取；可以重试，或用浏览器打开原文。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { retry += 1 }, modifier = Modifier.weight(1f)) { Text("重试") }
                    OutlinedButton(onClick = { openInBrowser() }, modifier = Modifier.weight(1f)) { Text("🌐 浏览器打开") }
                }
            }

            article != null -> {
                val a = article!!
                Text(text = a.title.ifBlank { item?.title.orEmpty() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (!item?.pubDate.isNullOrBlank()) {
                    Text(text = item?.pubDate.orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                    a.paragraphs.forEach { p ->
                        Text(text = p, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(
                    text = "正文为自动提取，可能包含导航或遗漏段落；排版以原文为准。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { retry += 1 }, modifier = Modifier.weight(1f)) { Text("重新抓取") }
                    OutlinedButton(onClick = { openInBrowser() }, modifier = Modifier.weight(1f)) { Text("🌐 浏览器打开") }
                }

                SectionCard(title = "翻译正文") {
                    FreeTranslateBlock(sourceText = a.text)

                    if (!aiConfig.isConfigured) {
                        Text(
                            text = "也可以配置个人 AI API，用 AI 翻译这篇正文（长文只翻译前 4000 字符）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth()) { Text("去配置 AI API") }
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
                        aiText?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }
}