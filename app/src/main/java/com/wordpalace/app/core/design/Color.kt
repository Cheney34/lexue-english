package com.wordpalace.app.core.design

import androidx.compose.ui.graphics.Color

// 品牌色取自旧版 res/values/colors.xml：brand #3D5A80 / brand_dark #24384F / splash_bg #EEF3F8
val LeXueBrand = Color(0xFF3D5A80)
val LeXueBrandDark = Color(0xFF24384F)
val LeXueSplashBg = Color(0xFFEEF3F8)

// 2.1 多邻国风格高饱和强调色（按钮 / 打卡 / 练习入口）
val DuoGreen = Color(0xFF58CC02)
val DuoGreenShadow = Color(0xFF46A302)
val DuoBlue = Color(0xFF1CB0F6)
val DuoBlueShadow = Color(0xFF1899D6)
val DuoGold = Color(0xFFFFC800)
val DuoGoldShadow = Color(0xFFE5A700)
val DuoRed = Color(0xFFFF4B4B)
val DuoRedShadow = Color(0xFFE63939)
val DuoPurple = Color(0xFFCE82FF)
val DuoPurpleShadow = Color(0xFFA568CC)

/** 浅色方案：以品牌蓝为主色，容器色为同一色相的浅色调 */
val LeXueLightColors = androidx.compose.material3.lightColorScheme(
    primary = LeXueBrand,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5E3FF),
    onPrimaryContainer = Color(0xFF001C38),
    secondary = Color(0xFF56687A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3E5FA),
    onSecondaryContainer = Color(0xFF101F2C),
    tertiary = Color(0xFF4F6B66),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD2EDE7),
    onTertiaryContainer = Color(0xFF0A201C),
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFFBFCFE),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E5EC),
    onSurfaceVariant = Color(0xFF43474E),
    outline = Color(0xFF73777F),
    outlineVariant = Color(0xFFC3C7CF),
    // M3 的 surfaceContainer* 系列覆盖为品牌蓝灰，避免卡片沿用基线紫
    surfaceTint = LeXueBrand,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F6FB),
    surfaceContainer = Color(0xFFEDF2F8),
    surfaceContainerHigh = Color(0xFFE7EDF4),
    surfaceContainerHighest = Color(0xFFE1E8F0),
    inverseSurface = Color(0xFF2E3135),
    inverseOnSurface = Color(0xFFF1F1F4),
)

/** 深色方案：背景沿用旧版深色底 #141A22，避免切壳时闪白 */
val LeXueDarkColors = androidx.compose.material3.darkColorScheme(
    primary = Color(0xFFA9C7EE),
    onPrimary = Color(0xFF15304D),
    primaryContainer = Color(0xFF2F4761),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFB7C8DB),
    onSecondary = Color(0xFF223240),
    secondaryContainer = Color(0xFF36495A),
    onSecondaryContainer = Color(0xFFD3E5F8),
    tertiary = Color(0xFFB2CCC5),
    onTertiary = Color(0xFF1C3530),
    tertiaryContainer = Color(0xFF334B46),
    onTertiaryContainer = Color(0xFFD0ECE3),
    background = Color(0xFF141A22),
    onBackground = Color(0xFFE2E6EC),
    surface = Color(0xFF141A22),
    onSurface = Color(0xFFE2E6EC),
    surfaceVariant = Color(0xFF3F464F),
    onSurfaceVariant = Color(0xFFC0C7D0),
    outline = Color(0xFF8A919B),
    outlineVariant = Color(0xFF3F464F),
    surfaceTint = Color(0xFFA9C7EE),
    surfaceContainerLowest = Color(0xFF0E141B),
    surfaceContainerLow = Color(0xFF171F28),
    surfaceContainer = Color(0xFF1B232D),
    surfaceContainerHigh = Color(0xFF252E38),
    surfaceContainerHighest = Color(0xFF303943),
    inverseSurface = Color(0xFFE2E6EC),
    inverseOnSurface = Color(0xFF2E3135),
)
