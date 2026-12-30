package com.wordpalace.app.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.library.LibraryStore
import com.wordpalace.app.ui.components.EmptyHint
import com.wordpalace.app.ui.components.PillBadge
import com.wordpalace.app.ui.components.PushButton
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 个人文库（2.3）：所有 OCR / AI 整理 / 手写笔记的列表页 */
@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenOcr: () -> Unit,
    isTab: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val scope = rememberCoroutineScope()
    val notes by LibraryStore.notes.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (isTab) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = "文库",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "笔记 OCR · AI 整理 · 个人文库",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(text = "个人文库", style = MaterialTheme.typography.headlineSmall)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            PushButton(
                text = "📷 OCR 识别新笔记",
                onClick = onOpenOcr,
                modifier = Modifier.weight(1f),
                containerColor = DuoBlue,
                shadowColor = DuoBlueShadow,
                height = 46.dp,
            )
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val n = LibraryStore.saveNote(title = "", content = "", source = "manual")
                        onOpenNote(n.id)
                    }
                },
                modifier = Modifier.weight(1f),
            ) { Text("新建空白笔记") }
        }

        Text(
            text = "共 ${notes.size} 篇 · 点一篇打开编辑，可在详情里用 AI 整理正文",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (notes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(spacing.xl),
                contentAlignment = Alignment.Center,
            ) {
                EmptyHint(
                    title = "文库还是空的",
                    description = "用「📷 OCR 识别新笔记」选一张笔记图片，识别后可以让 AI 整理并保存到这里。",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                items(notes, key = { it.id }) { note ->
                    ElevatedCard(
                        onClick = { onOpenNote(note.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = note.title.ifBlank { "（无标题）" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                PillBadge(text = sourceLabel(note.source))
                            }
                            if (note.content.isNotBlank()) {
                                Text(
                                    text = note.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = formatTime(note.updatedAt),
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

private fun sourceLabel(source: String): String = when (source) {
    "ocr" -> "OCR"
    "ai" -> "AI 整理"
    "manual" -> "手写"
    else -> source
}

private fun formatTime(ts: Long): String =
    if (ts <= 0L) "" else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ts))