package com.wordpalace.app.feature.knowledge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.wordpalace.app.core.design.LocalLeXueSpacing

/** 知识库页（Phase 1）：只有明确空状态，笔记/标签/搜索在 Phase 3 引入 */
@Composable
fun KnowledgeScreen(modifier: Modifier = Modifier) {
    val spacing = LocalLeXueSpacing.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Create,
            contentDescription = null,
            modifier = Modifier.size(spacing.iconLarge),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "知识库还没有内容",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = spacing.md, bottom = spacing.xs),
        )
        Text(
            text = "通用笔记、分类标签与本地搜索将在后续版本提供。\n英语词书与阅读收藏目前仍在旧版页面里。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
