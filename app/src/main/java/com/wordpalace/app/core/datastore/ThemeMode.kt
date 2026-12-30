package com.wordpalace.app.core.datastore

/** 主题模式（不依赖 Android 类型，便于纯 JVM 单元测试） */
enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        /** 解析持久化值；未知/缺失一律回退 SYSTEM */
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/** 主题相关设置的整体状态（DataStore 持久化） */
data class ThemeState(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
)
