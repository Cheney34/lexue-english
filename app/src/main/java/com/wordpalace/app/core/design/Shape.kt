package com.wordpalace.app.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 形状 token */
val LeXueShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** 间距 token（4dp 基准栅格） */
data class LeXueSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val iconLarge: Dp = 48.dp,
)

val LocalLeXueSpacing = staticCompositionLocalOf { LeXueSpacing() }

/** 层级 token（卡片默认 level1；悬浮层 level2/3） */
data class LeXueElevation(
    val level0: Dp = 0.dp,
    val level1: Dp = 1.dp,
    val level2: Dp = 3.dp,
    val level3: Dp = 6.dp,
)

val LocalLeXueElevation = staticCompositionLocalOf { LeXueElevation() }

/** 动效 token（毫秒） */
object LeXueMotion {
    const val FAST_MS = 150
    const val MEDIUM_MS = 300
    const val SLOW_MS = 500
}
