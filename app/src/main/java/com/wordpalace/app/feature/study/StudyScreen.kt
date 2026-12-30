package com.wordpalace.app.feature.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.study.DailyLogic
import com.wordpalace.app.core.study.PathLogic
import com.wordpalace.app.core.study.PathLesson
import com.wordpalace.app.core.study.PathStore
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.cardStats
import com.wordpalace.app.ui.components.LeXueProgressBar
import com.wordpalace.app.ui.components.SectionCard

/**
 * 学习页（2.0 原生版，对应旧版「背单词」首页）：待复习数 / 连续打卡 / 统计 / 近 7 天柱状图 / 当前词书。
 */
@Composable
fun StudyScreen(
    onStartReview: () -> Unit,
    onStartNew: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenNotebook: () -> Unit,
    onOpenSpell: () -> Unit = {},
    onOpenSpeak: () -> Unit = {},
    onOpenSentence: () -> Unit = {},
    onOpenLesson: (Int) -> Unit = {},
    onOpenListening: () -> Unit = {},
    onOpenMistakes: () -> Unit = {},
    onOpenRecite: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val daily by StudyStore.daily.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val books by StudyStore.books.collectAsStateWithLifecycle()

    val stats = cardStats(cards)
    val streak = DailyLogic.streak(daily)
    val recent = DailyLogic.recentDaily(daily)
    val weekTotal = recent.sumOf { it.reviewed }
    val maxN = maxOf(1, recent.maxOfOrNull { it.reviewed } ?: 0)
    val bookName = books.firstOrNull { it.id == settings.bookId }?.name ?: settings.bookId
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val pathDoneMap by PathStore.all.collectAsStateWithLifecycle()
    val pathDone = pathDoneMap[settings.bookId] ?: emptySet()
    val pathLessons = remember(ready, settings.bookId) {
        val words = (if (ready) StudyStore.bank else null)?.bookEntries(settings.bookId)?.map { it.word } ?: emptyList()
        PathLogic.lessons(words)
    }
    val currentLesson = PathLogic.current(pathDone, pathLessons.size)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.lg, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(text = "学习", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "每天一点，词库自然长大。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---------- 学习路径（2.7 多邻国式闯关） ----------
        if (pathLessons.isNotEmpty()) {
            SectionCard(title = "学习路径 · $bookName") {
                Text(
                    text = "每课 8 个词 · 每 5 课一个单元 · 已完成 ${PathLogic.doneCount(pathDone, pathLessons.size)} / ${pathLessons.size} 课",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LeXueProgressBar(
                    progress = PathLogic.progressPercent(pathDone, pathLessons.size) / 100f,
                    color = DuoGreen,
                )
                pathLessons.groupBy { it.unit }.forEach { (unit, list) ->
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "单元 $unit",
                            style = MaterialTheme.typography.labelLarge,
                            color = DuoBlue,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            list.forEach { lesson ->
                                PathNode(
                                    lesson = lesson,
                                    done = lesson.index in pathDone,
                                    unlocked = PathLogic.isUnlocked(lesson.index, pathDone),
                                    current = lesson.index == currentLesson,
                                    onClick = { onOpenLesson(lesson.index) },
                                )
                            }
                        }
                    }
                }
                if (currentLesson < 0) {
                    Text(
                        text = "🎉 当前词书的路径课程已全部完成！",
                        style = MaterialTheme.typography.titleMedium,
                        color = DuoGreen,
                    )
                } else {
                    FilledTonalButton(
                        onClick = { onOpenLesson(currentLesson) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("▶ 继续第 ${currentLesson + 1} 课") }
                }
            }
        }

        // ---------- 今日主卡 ----------
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            Column(
                modifier = Modifier.padding(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(text = "今天待复习", style = MaterialTheme.typography.labelMedium)
                        Text(text = "${stats.due}", style = MaterialTheme.typography.headlineMedium)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(text = "已连续打卡", style = MaterialTheme.typography.labelMedium)
                        Text(text = "$streak 天", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onStartReview, modifier = Modifier.weight(1f)) { Text("开始复习") }
                    FilledTonalButton(onClick = onStartNew, modifier = Modifier.weight(1f)) { Text("学新词") }
                }
                if (stats.due == 0) {
                    Text(
                        text = "暂无到期卡片，可以学几个新词",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // ---------- 统计 ----------
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            StatCell(label = "生词本", value = stats.total, modifier = Modifier.weight(1f))
            StatCell(label = "已掌握", value = stats.mastered, modifier = Modifier.weight(1f))
            StatCell(label = "巩固中", value = stats.learning + stats.newCount, modifier = Modifier.weight(1f))
        }

        // ---------- 近 7 天复习量 ----------
        SectionCard(title = "近 7 天复习量") {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (weekTotal == 0) "还没有记录" else "共 $weekTotal 次",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                recent.forEach { p ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(modifier = Modifier.height(70.dp), contentAlignment = Alignment.BottomCenter) {
                            val h = if (p.reviewed == 0) 2 else maxOf(4, (p.reviewed.toFloat() / maxN * 64f).toInt())
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height(h.dp)
                                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                            )
                        }
                        Text(
                            text = p.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // ---------- 专项练习（2.8） ----------
        SectionCard(title = "专项练习") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                FilledTonalButton(onClick = onOpenSpell, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text(text = "拼写练习", maxLines = 1) }
                FilledTonalButton(onClick = onOpenSpeak, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text(text = "跟读评测", maxLines = 1) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                FilledTonalButton(onClick = onOpenListening, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text(text = "🎧 听力练习", maxLines = 1) }
                FilledTonalButton(onClick = onOpenSentence, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text(text = "AI 批改", maxLines = 1) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                FilledTonalButton(onClick = onOpenMistakes, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text(text = "📕 错题本", maxLines = 1) }
                FilledTonalButton(onClick = onOpenRecite, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text(text = "🎙️ 随机朗诵", maxLines = 1) }
            }
            Text(
                text = "拼写看中文拼英文；跟读麦克风打分；听力听音选义；AI 批改造句；错题本重练错词；随机朗诵从词书抽 10 词并支持句子朗读。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---------- 当前词书 ----------
        SectionCard(title = "当前词书") {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(text = bookName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "「学新词」按词频顺序从这本书里取词，每天最多 ${settings.dailyNew} 个",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = onOpenBooks) { Text("换一本") }
            }
        }

        OutlinedButton(onClick = onOpenNotebook, modifier = Modifier.fillMaxWidth()) {
            Text("查看全部 ${stats.total} 个生词")
        }
    }
}

@Composable
private fun PathNode(
    lesson: PathLesson,
    done: Boolean,
    unlocked: Boolean,
    current: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalLeXueSpacing.current
    val bg = when {
        done -> DuoGreen
        current && unlocked -> DuoBlue
        unlocked && PathLogic.isBoss(lesson.index) -> DuoRed
        unlocked -> DuoGold
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(bg)
                .clickable(enabled = unlocked) { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = when {
                    done -> "✓"
                    !unlocked -> "🔒"
                    current -> "▶"
                    PathLogic.isBoss(lesson.index) -> "👑"
                    else -> "${lesson.index + 1}"
                },
                color = if (unlocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = if (PathLogic.isBoss(lesson.index)) "Boss ${lesson.index + 1}" else "第 ${lesson.index + 1} 课",
            style = MaterialTheme.typography.labelSmall,
            color = if (PathLogic.isBoss(lesson.index)) DuoRed else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatCell(label: String, value: Int, modifier: Modifier = Modifier) {
    val spacing = LocalLeXueSpacing.current
    ElevatedCard(modifier = modifier, shape = MaterialTheme.shapes.medium) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = spacing.md, horizontal = spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(text = "$value", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
