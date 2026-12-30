package com.wordpalace.app.feature.dict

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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.cardStateLabel
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.launch
import java.util.Locale

/** 词条详情（2.0 原生版）：释义 / 标签 / 发音 / 加入生词本 / 学习进度（对应旧版 wordSheet） */
@Composable
fun WordDetailScreen(
    word: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val bank = if (ready) StudyStore.bank else null
    val entry = remember(word, ready) { bank?.lemma(word) ?: bank?.lookup(word) }
    val card = cards.firstOrNull { it.id == word.lowercase() }
    val tags = remember(entry, ready) { bank?.tagNames(entry?.tag ?: "") ?: emptyList() }
    var adding by remember { mutableStateOf(false) }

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
            Text(
                text = if (card == null) "词典" else "生词本",
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        SectionCard(title = "词条") {
            Text(text = word, style = MaterialTheme.typography.headlineMedium)
            if (!entry?.phonetic.isNullOrEmpty()) {
                Text(
                    text = "[${entry?.phonetic}]",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (tags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    tags.forEach { tag -> TagChip(tag) }
                }
            }
            Text(
                text = entry?.trans?.ifEmpty { null } ?: "离线词库未收录该词",
                style = MaterialTheme.typography.bodyLarge,
            )
            TextButton(onClick = { speaker.speak(word) }) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(text = " 朗读", modifier = Modifier.padding(start = spacing.xxs))
            }
        }

        if (card == null) {
            Button(
                onClick = {
                    if (!adding) {
                        adding = true
                        scope.launch {
                            StudyStore.addWord(word)
                            adding = false
                        }
                    }
                },
                enabled = !adding,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("加入生词本") }
        } else {
            SectionCard(title = "学习进度") {
                InfoRow("状态", cardStateLabel(card))
                InfoRow("下次复习", formatDue(card.due))
                InfoRow("已答对", "${card.reps} 次 · 间隔 ${card.interval} 天")
                InfoRow("难度因子", String.format(Locale.US, "%.2f", card.ease))
                TextButton(onClick = { scope.launch { StudyStore.deleteCard(card.id) } }) {
                    Text("从生词本移除")
                }
            }
        }
    }
}

@Composable
private fun TagChip(text: String) {
    val spacing = LocalLeXueSpacing.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val spacing = LocalLeXueSpacing.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = spacing.xxs), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = spacing.md),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

private fun formatDue(due: Long, now: Long = System.currentTimeMillis()): String {
    if (due <= now) return "现在"
    val diff = due - now
    return when {
        diff < 3600_000L -> "${(diff / 60000L).coerceAtLeast(1)} 分钟后"
        diff < 86400_000L -> "${diff / 3600000L} 小时后"
        else -> "${diff / 86400_000L} 天后"
    }
}
