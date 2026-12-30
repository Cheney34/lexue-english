package com.wordpalace.app.feature.reading

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordpalace.app.core.design.LocalLeXueSpacing
import com.wordpalace.app.core.reading.Feed
import com.wordpalace.app.core.reading.FeedRepository
import com.wordpalace.app.core.reading.ReadingStore
import com.wordpalace.app.ui.components.EmptyHint
import com.wordpalace.app.ui.components.PillBadge
import com.wordpalace.app.ui.components.SectionCard

/**
 * 「阅读」一级页面（2.4 原生化）：
 * - 分级短文：15 篇原创短文，可按 全部 / 未读 / 收藏 筛选
 * - RSS 订阅：内置 feeds.json 订阅源目录（按分类展示），点进去在线拉取 RSS/Atom
 */
@Composable
fun ReadingScreen(
    onOpenArticle: (String) -> Unit,
    onOpenFeed: (name: String, url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalLeXueSpacing.current
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val articles by ReadingStore.articles.collectAsStateWithLifecycle()
    val readIds by ReadingStore.readIds.collectAsStateWithLifecycle()
    val starIds by ReadingStore.starIds.collectAsStateWithLifecycle()
    val categories = remember { FeedRepository.loadCategories(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(text = "阅读", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text(
                text = "分级短文 + RSS 订阅 · 原生阅读",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("分级短文", "RSS 订阅").forEachIndexed { index, label ->
                SegmentedButton(
                    selected = tab == index,
                    onClick = { tab = index },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                    icon = {},
                    label = { Text(label) },
                )
            }
        }

        if (tab == 0) {
            ArticleList(
                articles = articles,
                readIds = readIds,
                starIds = starIds,
                onOpenArticle = onOpenArticle,
            )
        } else {
            RssFeedList(categories = categories) { feed ->
                onOpenFeed(feed.name, feed.url)
            }
        }
    }
}

@Composable
private fun ArticleList(
    articles: List<com.wordpalace.app.core.reading.Article>,
    readIds: Set<String>,
    starIds: Set<String>,
    onOpenArticle: (String) -> Unit,
) {
    val spacing = LocalLeXueSpacing.current
    var filter by remember { mutableIntStateOf(0) }
    val shown = remember(articles, readIds, starIds, filter) {
        when (filter) {
            1 -> articles.filter { it.id !in readIds }
            2 -> articles.filter { it.id in starIds }
            else -> articles
        }
    }
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("全部", "未读", "收藏").forEachIndexed { index, label ->
                SegmentedButton(
                    selected = filter == index,
                    onClick = { filter = index },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                    icon = {},
                    label = { Text(label) },
                )
            }
        }
        if (shown.isEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(spacing.xl)) {
                EmptyHint(
                    title = if (filter == 2) "还没有收藏的短文" else "没有符合条件的短文",
                    description = "去「全部」里挑一篇读读吧。",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                items(shown, key = { it.id }) { a ->
                    ElevatedCard(
                        onClick = { onOpenArticle(a.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                PillBadge(text = "Lv.${a.level}")
                                PillBadge(text = a.topic)
                                if (a.id in readIds) PillBadge(text = "已读")
                                if (a.id in starIds) PillBadge(text = "★ 收藏")
                            }
                            Text(text = a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = a.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "约 ${a.body.sumOf { it.length }} 词 · ${a.keywords.size} 个关键词",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RssFeedList(
    categories: List<com.wordpalace.app.core.reading.FeedCategory>,
    onOpenFeed: (Feed) -> Unit,
) {
    val spacing = LocalLeXueSpacing.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        items(categories, key = { it.id }) { cat ->
            SectionCard(title = cat.name) {
                if (cat.desc.isNotBlank()) {
                    Text(
                        text = cat.desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                cat.feeds.forEachIndexed { index, feed ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenFeed(feed) }
                            .padding(vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                                Text(text = feed.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (feed.cn) PillBadge(text = "境内可直连") else PillBadge(text = "海外源")
                            }
                            if (feed.desc.isNotBlank()) {
                                Text(
                                    text = feed.desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(text = "Lv.${feed.level}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        if (categories.isEmpty()) {
            item { EmptyHint("没有可用的订阅源", "feeds.json 加载失败") }
        }
    }
}