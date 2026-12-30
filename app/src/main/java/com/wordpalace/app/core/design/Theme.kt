package com.wordpalace.app.core.design

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import com.wordpalace.app.core.datastore.ThemeMode

/**
 * LeXue 主题：Light / Dark / System + Android 12+ 动态取色，取不到时回退品牌色。
 * 所有颜色/字体/圆角/间距/层级都来自 core.design 的 token，页面不得硬编码。
 */
@Composable
fun LeXueTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> LeXueDarkColors
        else -> LeXueLightColors
    }
    CompositionLocalProvider(
        LocalLeXueSpacing provides LeXueSpacing(),
        LocalLeXueElevation provides LeXueElevation(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LeXueTypography,
            shapes = LeXueShapes,
            content = content,
        )
    }
}
