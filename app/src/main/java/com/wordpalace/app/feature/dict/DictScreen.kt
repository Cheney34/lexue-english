package com.wordpalace.app.feature.dict

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.study.StudyStore

/**
 * 词典页（2.0 原生版，离线 26,202 词）：前缀 → 中文释义包含 → 包含兜底，行为对齐旧版 dict.js search。
 */
@Composable
fun DictScreen(
    onOpenWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val results = remember(query, ready) {
        val q = query.trim()
        if (q.isEmpty() || !ready) emptyList() else (StudyStore.bank?.search(q, "all", 40) ?: emptyList())
    }
    val wordCount = if (ready) (StudyStore.bank?.count ?: 0) else 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.lg),
    ) {
        Text(text = "词典", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(top = spacing.md),
            singleLine = true,
            placeholder = { Text("输入英文单词或中文释义") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            shape = MaterialTheme.shapes.large,
        )
        Text(
            text = if (ready) "离线词库 $wordCount 词 · 词形自动还原（studies → study）" else "词库加载中…",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.sm, bottom = spacing.xs),
        )
        when {
            query.isBlank() -> Box(
                modifier = Modifier.fillMaxSize().padding(spacing.xl),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(text = "离线查词", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "支持前缀（app → apple…）、中文释义包含、包含兜底；点一条结果看详情，并可一键加入生词本。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            results.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(spacing.xl),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "离线词库没有找到「${query.trim()}」",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = spacing.xl),
            ) {
                items(results, key = { it.word }) { e ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenWord(e.word) }
                            .padding(vertical = spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(text = e.word, style = MaterialTheme.typography.titleMedium)
                            if (e.phonetic.isNotEmpty()) {
                                Text(
                                    text = "  [${e.phonetic}]",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = e.trans.ifEmpty { "（暂无释义）" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
