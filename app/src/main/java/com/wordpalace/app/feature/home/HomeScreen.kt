package com.wordpalace.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.content.DailyContent
import com.wordpalace.app.core.content.DailyPack
import com.wordpalace.app.core.design.DuoBlue
import com.wordpalace.app.core.design.DuoBlueShadow
import com.wordpalace.app.core.design.DuoGold
import com.wordpalace.app.core.design.DuoGreen
import com.wordpalace.app.core.design.DuoGreenShadow
import com.wordpalace.app.core.design.DuoPurple
import com.wordpalace.app.core.design.DuoRed
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.gamify.GamifyLogic
import com.wordpalace.app.core.gamify.GamifyStore
import com.wordpalace.app.core.study.DailyLogic
import com.wordpalace.app.core.study.PathLogic
import com.wordpalace.app.core.study.PathStore
import com.wordpalace.app.core.study.DailyRow
import com.wordpalace.app.core.study.StudyStore
import com.wordpalace.app.core.study.cardStats
import com.wordpalace.app.ui.components.EmptyHint
import com.wordpalace.app.ui.components.LeXueProgressBar
import com.wordpalace.app.ui.components.PillBadge
import com.wordpalace.app.ui.components.ProgressRing
import com.wordpalace.app.ui.components.PushButton
import com.wordpalace.app.ui.components.SectionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 首页 Dashboard（2.1 多邻国风格改版）：
 * - 顶部：连续打卡火焰 + XP 胶囊
 * - 今日目标：XP 进度环（打卡积分）+ 今日已学/复习
 * - 立体按钮：开始复习 / 学新词；专项练习：拼写练习 / 跟读评测 / AI 造句批改
 * - 每日内容：每日美句 / 每日知识 / 历史上的今天（全部来自离线 assets/data）
 * - 快捷入口：词书 / 离线词典 / 生词本 + 最近学习记录
 */
@Composable
fun HomeScreen(
    onStartReview: () -> Unit,
    onStartNew: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenDict: () -> Unit,
    onOpenNotebook: () -> Unit,
    onOpenSpell: () -> Unit,
    onOpenSentence: () -> Unit,
    onOpenSpeak: () -> Unit,
    onOpenLibrary: () -> Unit = {},
    onOpenOcr: () -> Unit = {},
    onOpenLesson: (Int) -> Unit = {},
    onOpenListening: () -> Unit = {},
    onOpenMistakes: () -> Unit = {},
    onOpenRecite: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    val cards by StudyStore.cards.collectAsStateWithLifecycle()
    val daily by StudyStore.daily.collectAsStateWithLifecycle()
    val settings by StudyStore.settings.collectAsStateWithLifecycle()
    val books by StudyStore.books.collectAsStateWithLifecycle()
    val ready by StudyStore.ready.collectAsStateWithLifecycle()
    val gamify by GamifyStore.state.collectAsStateWithLifecycle()

    val todayDate = remember { LocalDate.now() }
    val today = remember { todayDate.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)) }
    val monthDay = remember { "${todayDate.monthValue}月${todayDate.dayOfMonth}日" }
    val stats = cardStats(cards)
    val streak = DailyLogic.streak(daily)
    val todayKey = DailyLogic.dayKey()
    val todayRow = daily[todayKey] ?: DailyRow(todayKey)
    val weekTotal = DailyLogic.recentDaily(daily).sumOf { it.reviewed }
    val currentBook = books.firstOrNull { it.id == settings.bookId }?.name ?: settings.bookId
    val wordCount = if (ready) (StudyStore.bank?.count ?: 0) else 0
    val pathDoneMap by PathStore.all.collectAsStateWithLifecycle()
    val pathDone = pathDoneMap[settings.bookId] ?: emptySet()
    val pathLessons = (if (ready) StudyStore.bank?.bookEntries(settings.bookId)?.map { it.word } else null)?.let { PathLogic.lessons(it) } ?: emptyList()
    val currentLesson = PathLogic.current(pathDone, pathLessons.size)

    val level = GamifyLogic.levelFor(gamify.totalXp)
    val todayXp = GamifyLogic.todayXp(gamify, todayKey)
    val goalProgress = GamifyLogic.goalProgress(gamify, todayKey)
    val goalDone = goalProgress >= 1f
    val (xpIn, xpNeed) = GamifyLogic.xpInLevel(gamify.totalXp)

    var pack by remember { mutableStateOf<DailyPack?>(null) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { DailyContent.load(context) }
        pack = DailyContent.packFor(todayDate)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.lg, bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        // ---------- 顶部：标题 + 打卡 / XP ----------
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = "乐学",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = today,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillBadge(
                    text = "🔥 $streak 天",
                    containerColor = DuoGold.copy(alpha = 0.24f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                PillBadge(
                    text = "⭐ ${gamify.totalXp} XP",
                    containerColor = DuoBlue.copy(alpha = 0.18f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // ---------- 今日目标（打卡积分） ----------
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier.padding(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(
                        progress = goalProgress,
                        size = 66.dp,
                        stroke = 8.dp,
                        color = if (goalDone) DuoGreen else DuoBlue,
                    ) {
                        Text(
                            text = "${(goalProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.width(spacing.md))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(
                            text = "今日目标 · ${gamify.goalXp} XP",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = when {
                                goalDone -> "🎉 今日目标达成，已打卡"
                                todayXp > 0 -> "已打卡 · 今日 +$todayXp XP"
                                else -> "学一次就能打卡，拿第一笔 XP"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Lv.$level · 本级 $xpIn / $xpNeed XP 升级",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                LeXueProgressBar(
                    progress = goalProgress,
                    color = if (goalDone) DuoGreen else DuoBlue,
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "今日新学 ${todayRow.learned} 词 · 复习 ${todayRow.reviewed} 次",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (stats.due > 0) "${stats.due} 个到期" else "暂无到期",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (stats.due > 0) DuoGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // ---------- 主行动按钮 ----------
        PushButton(
            text = if (stats.due > 0) "⚡ 开始复习 · ${stats.due} 个到期" else "⚡ 开始复习",
            onClick = onStartReview,
            modifier = Modifier.fillMaxWidth(),
            containerColor = DuoGreen,
            shadowColor = DuoGreenShadow,
        )
        PushButton(
            text = "📖 学新词 · 每日 ${settings.dailyNew} 个",
            onClick = onStartNew,
            modifier = Modifier.fillMaxWidth(),
            containerColor = DuoBlue,
            shadowColor = DuoBlueShadow,
            height = 48.dp,
        )

        // ---------- 学习路径（2.7 多邻国式闯关） ----------
        if (pathLessons.isNotEmpty()) {
            SectionCard(title = "学习路径 · 闯关") {
                Text(
                    text = "已完成 ${PathLogic.doneCount(pathDone, pathLessons.size)} / ${pathLessons.size} 课 · 每课 8 个词，四选一即时反馈",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LeXueProgressBar(
                    progress = PathLogic.progressPercent(pathDone, pathLessons.size) / 100f,
                    color = DuoGreen,
                )
                val cur = currentLesson
                if (cur >= 0 && cur < pathLessons.size) {
                    val curBoss = PathLogic.isBoss(cur)
                    Text(
                        text = if (curBoss) "下一关：👑 Boss 关 · 第 ${cur + 1} 课（单元 ${pathLessons[cur].unit}）" else "下一课：第 ${cur + 1} 课（单元 ${pathLessons[cur].unit}）",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    PushButton(
                        text = if (curBoss) "⚔️ 挑战 Boss 关 · 第 ${cur + 1} 课" else "▶ 开始第 ${cur + 1} 课",
                        onClick = { onOpenLesson(cur) },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = DuoBlue,
                        shadowColor = DuoBlueShadow,
                        height = 48.dp,
                    )
                } else {
                    Text(
                        text = "🎉 当前词书的路径课程已全部完成！",
                        style = MaterialTheme.typography.titleMedium,
                        color = DuoGreen,
                    )
                }
            }
        }

        // ---------- 专项练习 ----------
        Text(text = "专项练习", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            PracticeTile(
                emoji = "✍️",
                title = "拼写练习",
                subtitle = "看中文拼英文",
                color = DuoPurple,
                modifier = Modifier.weight(1f),
                onClick = onOpenSpell,
            )
            PracticeTile(
                emoji = "🎤",
                title = "跟读评测",
                subtitle = "朗读打分",
                color = DuoGold,
                modifier = Modifier.weight(1f),
                onClick = onOpenSpeak,
            )
            PracticeTile(
                emoji = "🤖",
                title = "AI 造句批改",
                subtitle = "AI 评分润色",
                color = DuoBlue,
                modifier = Modifier.weight(1f),
                onClick = onOpenSentence,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            PracticeTile(
                emoji = "🎧",
                title = "听力练习",
                subtitle = "听音选义",
                color = DuoGreen,
                modifier = Modifier.weight(1f),
                onClick = onOpenListening,
            )
            PracticeTile(
                emoji = "📕",
                title = "错题本",
                subtitle = "错题重练",
                color = DuoRed,
                modifier = Modifier.weight(1f),
                onClick = onOpenMistakes,
            )
            PracticeTile(
                emoji = "🎙️",
                title = "随机朗诵",
                subtitle = "10 词 + 句子",
                color = DuoPurple,
                modifier = Modifier.weight(1f),
                onClick = onOpenRecite,
            )
        }

        // ---------- 每日美句 ----------
        pack?.quote?.let { q ->
            SectionCard(title = "每日美句") {
                Text(
                    text = "“${q.text}”",
                    style = MaterialTheme.typography.bodyLarge,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                )
                if (q.zh.isNotEmpty()) {
                    Text(
                        text = q.zh,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "— ${q.author}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // ---------- 每日知识 ----------
        pack?.fact?.let { f ->
            SectionCard(title = "每日知识") {
                Text(text = f.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = f.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---------- 历史上的今天 ----------
        SectionCard(title = "历史上的今天 · $monthDay") {
            val history = pack?.history.orEmpty()
            if (history.isEmpty()) {
                Text(
                    text = "今天的条目暂未收录，看看上面的每日知识吧。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                history.forEach { e ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "${e.year}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(48.dp),
                        )
                        Text(
                            text = e.text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // ---------- 快捷入口 ----------
        Text(text = "快捷入口", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            QuickEntry(
                emoji = "📚",
                title = "词书",
                subtitle = if (ready) "${books.size} 本 · 当前 $currentBook" else "加载中…",
                modifier = Modifier.weight(1f),
                onClick = onOpenBooks,
            )
            QuickEntry(
                emoji = "🔍",
                title = "离线词典",
                subtitle = if (ready) "$wordCount 词 · 拼写与中文查词" else "加载中…",
                modifier = Modifier.weight(1f),
                onClick = onOpenDict,
            )
            QuickEntry(
                emoji = "📒",
                title = "生词本",
                subtitle = "${stats.total} 个 · 已掌握 ${stats.mastered}",
                modifier = Modifier.weight(1f),
                onClick = onOpenNotebook,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            QuickEntry(
                emoji = "🗂️",
                title = "个人文库",
                subtitle = "OCR 笔记 · AI 整理成文库",
                modifier = Modifier.weight(1f),
                onClick = onOpenLibrary,
            )
            QuickEntry(
                emoji = "📷",
                title = "笔记 OCR",
                subtitle = "拍/选笔记图片 → 离线识字 → AI 整理",
                modifier = Modifier.weight(1f),
                onClick = onOpenOcr,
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
private fun PracticeTile(
    emoji: String,
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(color.copy(alpha = 0.18f))
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.sm, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Text(text = emoji, fontSize = 22.sp)
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuickEntry(
    emoji: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Text(text = emoji, fontSize = 20.sp)
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}