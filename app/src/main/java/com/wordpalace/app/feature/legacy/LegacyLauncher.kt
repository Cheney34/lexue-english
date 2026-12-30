package com.wordpalace.app.feature.legacy

import android.content.Context
import android.content.Intent
import com.wordpalace.app.MainActivity

/**
 * Legacy 路由入口：显式拉起旧的 WebView 壳（MainActivity），旧 JS / Bridge / IndexedDB 原样复用。
 * 反向回来：MainActivity 的返回键处理逻辑不变，未消费时 finish() 即回到 Compose 壳。
 */
fun openLegacy(context: Context) {
    context.startActivity(Intent(context, MainActivity::class.java))
}
