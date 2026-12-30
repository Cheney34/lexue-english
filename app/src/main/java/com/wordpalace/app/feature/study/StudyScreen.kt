package com.wordpalace.app.feature.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.ui.components.SectionCard

/**
 * 学习页（Phase 1）：英语专项仍整体走 Legacy WebView；新学科入口先占位。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyScreen(
    onOpenLegacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current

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
                text = "英语专项仍由旧版页面承载；新的学科工具会在这里逐步出现。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard(title = "英语 · 旧版页面（Legacy）") {
            Text(
                text = "词书、词典、背词复习、记忆宫殿、OCR 识词、阅读与 RSS 全部保留在旧版页面内，" +
                    "数据仍在原来的 IndexedDB，不迁移、不清空。",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                listOf(
                    "背单词 / 复习",
                    "记忆宫殿 / 图片",
                    "词典 / 词书",
                    "阅读 / RSS",
                    "OCR 识词",
                ).forEach { label -> FeatureTag(label) }
            }
            Button(onClick = onOpenLegacy) { Text("打开旧版英语学习") }
        }

        SectionCard(title = "其他学科（即将上线）") {
            PlaceholderRow("历史")
            HorizontalDivider()
            PlaceholderRow("哲学")
            HorizontalDivider()
            PlaceholderRow("政治与时事")
            HorizontalDivider()
            PlaceholderRow("其他学科")
        }
    }
}

@Composable
private fun FeatureTag(label: String) {
    val spacing = LocalLeXueSpacing.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
        )
    }
}

@Composable
private fun PlaceholderRow(name: String) {
    val spacing = LocalLeXueSpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "即将上线",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
