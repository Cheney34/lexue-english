package com.wordpalace.app.feature.speech

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.speech.rememberSpeaker
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.ui.components.SectionCard

/** 跟读评测练习：从生词本（优先到期）或当前词书里取词，逐个跟读打分 */
@Composable
fun SpeakPracticeScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val speaker = rememberSpeaker()
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val bank = if (ready) StudyStore.bank else null

    val pool = remember(cards, ready, settings.bookId) {
        val fromCards = cards.sortedBy { it.due }.map { it.word }
        if (fromCards.isNotEmpty()) fromCards
        else bank?.bookEntries(settings.bookId)?.take(80)?.map { it.word } ?: emptyList()
    }
    var idx by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.md, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "跟读评测", style = MaterialTheme.typography.headlineSmall)
        }

        if (pool.isEmpty()) {
            Text(
                text = "还没有可练习的单词，先去学习页学几个新词吧。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val word = pool[idx % pool.size]
            val entry = remember(word, ready) { bank?.lookup(word) ?: bank?.lemma(word) }

            SectionCard(title = "第 ${idx % pool.size + 1} / ${pool.size} 个") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(text = word, style = MaterialTheme.typography.headlineMedium)
                    if (!entry?.phonetic.isNullOrEmpty()) {
                        Text(
                            text = "[${entry?.phonetic}]",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = entry?.trans?.ifEmpty { null } ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            PronunciationChecker(word = word, modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                OutlinedButton(
                    onClick = { speaker.speak(word) },
                    modifier = Modifier.weight(1f),
                ) { Text("🔊 听示范") }
                OutlinedButton(
                    onClick = { idx = (idx + 1) % pool.size },
                    modifier = Modifier.weight(1f),
                ) { Text("换一个词 →") }
            }

            Text(
                text = "评测使用系统语音识别（需联网或设备自带离线识别），把识别到的英文与目标单词比对后给出 0–100 分。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}