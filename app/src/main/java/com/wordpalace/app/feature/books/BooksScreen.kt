package com.wordpalace.app.feature.books

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.study.StudyStore
import kotlinx.coroutines.launch

/** 词书列表（2.0 原生版）：10 本内置词书，点一本即设为当前词书 */
@Composable
fun BooksScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = LocalLeXueSpacing.current
    val books by StudyStore.books.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val learnedByBook = remember(cards) { cards.groupingBy { it.bookId }.eachCount() }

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
            Text(text = "词书", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            text = "选一本正在背的词书；「学新词」会按词频顺序从当前词书里取还没学过的词。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (books.isEmpty()) {
            Text(
                text = "词书加载中…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.xl),
            )
        }
        books.forEach { b ->
            val selected = b.id == settings.bookId
            val learned = learnedByBook[b.id] ?: 0
            ElevatedCard(
                onClick = { scope.launch { StudyStore.setBookId(b.id) } },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(bookColor(b.color), CircleShape)
                    )
                    Column(
                        modifier = Modifier.weight(1f).padding(start = spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(text = b.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = b.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "共 ${b.count} 词 · 本词书生词 ${learned} 个",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (selected) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "当前词书",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

private fun bookColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color(0xFF3D5A80)
}
