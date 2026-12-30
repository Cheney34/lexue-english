package com.wordpalace.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wordpalace.app.ui.LeXueDestination

/**
 * LiquidDock：玻璃拟态悬浮底部导航（2.1 多邻国风格改版）。
 * - 半透明渐变底 + 1dp 高光描边 + 柔和投影，深浅色主题自动切换透明度
 * - 选中项有胶囊高亮底色与品牌色图标
 */
@Composable
fun LiquidDock(
    destinations: List<LeXueDestination>,
    currentRoute: String,
    onSelect: (LeXueDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    val shape = RoundedCornerShape(30.dp)
    val glass = Brush.verticalGradient(
        listOf(
            cs.surface.copy(alpha = if (dark) 0.86f else 0.80f),
            cs.surface.copy(alpha = if (dark) 0.68f else 0.62f),
        )
    )
    val borderBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.30f else 0.90f),
            Color.White.copy(alpha = if (dark) 0.05f else 0.20f),
        )
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(bottom = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 16.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = cs.primary.copy(alpha = 0.25f),
                    spotColor = cs.primary.copy(alpha = 0.25f),
                )
                .clip(shape)
                .background(glass)
                .border(1.dp, borderBrush, shape)
                .padding(horizontal = 6.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { d ->
                    val selected = d.route == currentRoute
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) cs.primary.copy(alpha = if (dark) 0.30f else 0.14f) else Color.Transparent
                            )
                            .clickable { onSelect(d) }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = d.icon,
                            contentDescription = d.label,
                            tint = if (selected) cs.primary else cs.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = d.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) cs.primary else cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}