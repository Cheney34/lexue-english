package com.wordpalace.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.ui.components.EmptyHint
import com.wordpalace.app.ui.components.SectionCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 首页 Dashboard（Phase 1）：今日计划 / 今日待复习 / 快捷入口 / 最近记录。
 * 旧数据（IndexedDB）尚未迁移，所有卡片显示明确的空状态，不编造任何数字。
 */
@Composable
fun HomeScreen(
    onOpenLegacy: () -> Unit,
    onOpenKnowledge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val today = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))
    }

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

        SectionCard(title = "今日学习计划") {
            EmptyHint(
                title = "还没有学习计划",
                description = "学习计划与每日任务将在后续版本提供；现在可以先去旧版背词。",
            )
        }

        SectionCard(title = "今日待复习") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "复习数量待接入", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "英语词卡复习数据将在数据迁移阶段接入，当前不显示任何估算值。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(onClick = onOpenLegacy) { Text("打开旧版英语学习") }
        }

        Text(text = "快捷入口", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            QuickEntry(
                title = "英语复习",
                subtitle = "旧版 · 词卡与词书",
                modifier = Modifier.weight(1f),
                onClick = onOpenLegacy,
            )
            QuickEntry(
                title = "阅读",
                subtitle = "旧版 · 外刊与 RSS",
                modifier = Modifier.weight(1f),
                onClick = onOpenLegacy,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            QuickEntry(
                title = "OCR 识词",
                subtitle = "旧版 · 拍照取词",
                modifier = Modifier.weight(1f),
                onClick = onOpenLegacy,
            )
            QuickEntry(
                title = "知识库",
                subtitle = "笔记与搜索（筹备中）",
                modifier = Modifier.weight(1f),
                onClick = onOpenKnowledge,
            )
        }

        SectionCard(title = "最近学习记录") {
            EmptyHint(
                title = "暂无学习记录",
                description = "完成一次复习或记录后，这里会出现最近的学习动态。",
            )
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
