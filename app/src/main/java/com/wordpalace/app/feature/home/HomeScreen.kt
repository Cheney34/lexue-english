package com.wordpalace.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.study.DailyLogic
import com.wordpalace.app.core.study.DailyRow
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.cardStats
import com.wordpalace.app.ui.components.EmptyHint
import com.wordpalace.app.ui.components.SectionCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 首页 Dashboard（2.0 原生版）：数字全部来自本地真实数据（cards / daily / settings），
 * 不再有任何「待接入」占位。
 */
@Composable
fun HomeScreen(
    onStartReview: () -> Unit,
    onStartNew: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenDict: () -> Unit,
    onOpenNotebook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val daily by StudyStore.daily.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val books by StudyStore.books.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()

    val today = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))
    }
    val stats = cardStats(cards)
    val streak = DailyLogic.streak(daily)
    val todayKey = DailyLogic.dayKey()
    val todayRow = daily[todayKey] ?: DailyRow(todayKey)
    val weekTotal = DailyLogic.recentDaily(daily).sumOf { it.reviewed }
    val currentBook = books.firstOrNull { it.id == settings.bookId }?.name ?: settings.bookId
    val wordCount = if (ready) (StudyStore.bank?.count ?: 0) else 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.lg, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(text = "乐学", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = today,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---------- 今日学习计划 ----------
        SectionCard(title = "今日学习计划") {
            Text(text = currentBook, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "今日已学 ${todayRow.learned} 个新词 · 已复习 ${todayRow.reviewed} 次",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onStartNew) {
                Text("学新词（每日 ${settings.dailyNew} 个）")
            }
        }

        // ---------- 今日待复习 ----------
        SectionCard(title = "今日待复习") {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        text = "${stats.due}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(text = "到期单词", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        text = "$streak",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(text = "连续打卡（天）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        text = "${stats.total}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(text = "生词本", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Button(onClick = onStartReview, modifier = Modifier.fillMaxWidth()) {
                Text("开始复习")
            }
        }

        // ---------- 快捷入口 ----------
        Text(text = "快捷入口", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            QuickEntry(
                title = "学新词",
                subtitle = "当前词书 · 每日 ${settings.dailyNew} 个",
                modifier = Modifier.weight(1f),
                onClick = onStartNew,
            )
            QuickEntry(
                title = "词书",
                subtitle = if (ready) "${books.size} 本可选" else "加载中…",
                modifier = Modifier.weight(1f),
                onClick = onOpenBooks,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            QuickEntry(
                title = "离线词典",
                subtitle = if (ready) "$wordCount 词 · 拼写与中文查词" else "加载中…",
                modifier = Modifier.weight(1f),
                onClick = onOpenDict,
            )
            QuickEntry(
                title = "生词本",
                subtitle = "共 ${stats.total} 个 · 已掌握 ${stats.mastered}",
                modifier = Modifier.weight(1f),
                onClick = onOpenNotebook,
            )
        }

        // ---------- 最近学习记录 ----------
        SectionCard(title = "最近学习记录") {
            if (todayRow.reviewed == 0 && todayRow.learned == 0) {
                EmptyHint(
                    title = "今天还没有学习记录",
                    description = "完成一次复习或新词学习后，这里会出现今天的记录。",
                )
            } else {
                EmptyHint(
                    title = "今天复习 ${todayRow.reviewed} 次 · 新学 ${todayRow.learned} 个",
                    description = "近 7 天累计复习 $weekTotal 次。",
                )
            }
        }
    }
}

@Composable
private fun QuickEntry(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}
