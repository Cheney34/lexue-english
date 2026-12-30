package com.wordpalace.app.feature.reading

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.ai.AiClient
import com.wordpalace.app.core.ai.AiConfigStore
import com.wordpalace.app.core.ai.AiGrading
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.reading.FeedRepository
import com.wordpalace.app.core.reading.RssItem
import com.wordpalace.app.ui.components.EmptyHint
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/** 某个 RSS 订阅源的文章列表（在线拉取 + 解析） */
@Composable
fun FeedScreen(
    name: String,
    url: String,
    onBack: () -> Unit,
    onOpenItem: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    var items by remember(url) { mutableStateOf(FeedRepository.cached(url) ?: emptyList()) }
    var loading by remember(url) { mutableStateOf(items.isEmpty()) }
    var error by remember(url) { mutableStateOf<String?>(null) }
    var refresh by remember(url) { mutableIntStateOf(0) }

    LaunchedEffect(url, refresh) {
        if (refresh == 0) {
            val cached = FeedRepository.cached(url)
            if (cached != null) {
                items = cached
                loading = false
                return@LaunchedEffect
            }
        }
        loading = true
        error = null
        val res = FeedRepository.fetchFeed(url)
        loading = false
        res.fold(
            onSuccess = { items = it },
            onFailure = { error = it.message ?: "加载失败" },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "RSS 订阅 · 在线拉取",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { refresh += 1 }, enabled = !loading) { Text("刷新") }
        }

        when {
            loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(text = "正在拉取 RSS…", style = MaterialTheme.typography.bodyMedium)
            }

            error != null && items.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                Text(text = "⚠ $error", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Text(
                    text = "可能原因：该源在当前网络下无法访问、地址已失效，或不是有效的 RSS/Atom。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = { refresh += 1 }, modifier = Modifier.fillMaxWidth()) { Text("重试") }
            }

            items.isEmpty() -> EmptyHint("这个订阅源暂时没有文章", "点右上角「刷新」重试。")

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                itemsIndexed(items, key = { index, _ -> index }) { index, item ->
                    ElevatedCard(
                        onClick = { onOpenItem(index) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Text(text = item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (item.summary.isNotBlank()) {
                                Text(
                                    text = item.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (item.pubDate.isNotBlank()) {
                                Text(
                                    text = item.pubDate,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** RSS 单篇文章（摘要 + 浏览器打开原文 + AI 翻译） */
@Composable
fun FeedItemScreen(
    url: String,
    index: Int,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenReader: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val item: RssItem? = remember(url, index) { FeedRepository.cached(url)?.getOrNull(index) }
    val aiConfig by AiConfigStore.config.collectAsStateWithLifecycle()

    var aiLoading by remember { mutableStateOf(false) }
    var aiText by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    fun runTranslate() {
        val it0 = item ?: return
        if (aiLoading) return
        val cfg = AiConfigStore.config.value
        if (!cfg.isConfigured) {
            aiError = "尚未配置 AI API"
            return
        }
        aiLoading = true
        aiError = null
        aiText = null
        val source = buildString {
            append(it0.title)
            if (it0.summary.isNotBlank()) append("\n\n").append(it0.summary)
        }
        scope.launch {
            val res = AiClient.chat(
                config = cfg,
                messages = listOf(
                    AiClient.Message("system", AiGrading.SYSTEM_TEACHER),
                    AiClient.Message("user", AiGrading.translationPrompt(source)),
                ),
                maxTokens = 1000,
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
            Text(text = "订阅文章", style = MaterialTheme.typography.headlineSmall)
        }

        if (item == null) {
            Text(text = "条目已失效，请返回订阅列表刷新。", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(text = item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (item.pubDate.isNotBlank()) {
                Text(text = item.pubDate, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (item.summary.isNotBlank()) {
                Text(text = item.summary, style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(
                    text = "该订阅源没有提供摘要，点下面按钮到浏览器阅读全文。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PushButton(
                text = "📖 在应用内阅读全文",
                onClick = onOpenReader,
                modifier = Modifier.fillMaxWidth(),
                containerColor = DuoGreen,
                shadowColor = DuoGreenShadow,
                height = 48.dp,
            )

            PushButton(
                text = "🌐 在浏览器打开原文",
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.link)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                containerColor = DuoBlue,
                shadowColor = DuoBlueShadow,
                height = 48.dp,
            )

            SectionCard(title = "翻译") {
                val freeSource = item?.let {
                    buildString {
                        append(it.title)
                        if (it.summary.isNotBlank()) append("\n\n").append(it.summary)
                    }
                }.orEmpty()
                FreeTranslateBlock(sourceText = freeSource)

                if (!aiConfig.isConfigured) {
                    Text(
                        text = "也可以配置个人 AI API，用 AI 翻译标题和摘要。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth()) {
                        Text("去配置 AI API")
                    }
                } else {
                    PushButton(
                        text = if (aiLoading) "AI 翻译中…" else "🤖 翻译标题和摘要",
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