package com.wordpalace.app.feature.notebook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.STATE_LEARNING
import com.wordpalace.app.core.study.STATE_NEW
import com.wordpalace.app.core.study.STATE_REVIEW
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.cardStateLabel
import kotlinx.coroutines.launch

/** 生词本（2.0 原生版，对齐旧版 view-review.js openNotebook）：筛选 / 朗读 / 删除 / 进词条详情 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookScreen(
    onBack: () -> Unit,
    onOpenWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    var filter by remember { mutableStateOf("all") }

    val filtered = remember(cards, filter) {
        cards.filter { c ->
            when (filter) {
                "all" -> true
                "mastered" -> c.interval >= 21
                "review" -> c.state == STATE_REVIEW && c.interval < 21
                else -> c.state == filter
            }
        }.sortedByDescending { it.createdAt }.take(300)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "生词本", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Text(
                text = "共 ${cards.size} 个",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            listOf(
                "all" to "全部",
                STATE_NEW to "新词",
                STATE_LEARNING to "巩固中",
                "review" to "复习中",
                "mastered" to "已掌握",
            ).forEach { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label) },
                )
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "这里还没有单词",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = spacing.xl),
            ) {
                items(filtered, key = { it.id }) { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenWord(c.word) }
                            .padding(vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                            Text(
                                text = if (c.phonetic.isNotEmpty()) "${c.word}  [${c.phonetic}]" else c.word,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = c.trans.ifEmpty { "（暂无释义）" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = cardStateLabel(c),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        IconButton(onClick = { speaker.speak(c.word) }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "朗读")
                        }
                        IconButton(onClick = { scope.launch { StudyStore.deleteCard(c.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除")
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
