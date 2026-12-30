package com.wordpalace.app.core.study

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 一次性迁移：在隐藏 WebView 里用旧版同源（https://appassets.local）打开 migrate.html，
 * 读 IndexedDB(wordpalace) 的 cards / daily 与 localStorage wp.settings，再经 JS Bridge 交回原生。
 * 旧数据只读不写；成功 / 失败 / 超时都只尝试一次（SharedPreferences 记标志）。
 */
object LegacyMigration {
    private const val PREFS = "lexue_migration"
    private const val KEY_ATTEMPTED = "legacy_idb_attempted_v1"
    private const val HOST = "appassets.local"

    private class Bridge(private val onData: (String) -> Unit) {
        @JavascriptInterface
        fun onLegacyData(json: String) {
            onData(json)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun runIfNeeded(activity: Activity) {
        val sp = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (sp.getBoolean(KEY_ATTEMPTED, false)) return
        val main = Handler(Looper.getMainLooper())
        val done = AtomicBoolean(false)
        var webView: WebView? = null

        fun finish(json: String?) {
            if (!done.compareAndSet(false, true)) return
            main.post {
                try {
                    sp.edit().putBoolean(KEY_ATTEMPTED, true).apply()
                    if (json != null) StudyStore.importLegacyJson(json)
                } catch (_: Exception) {
                }
                try {
                    webView?.destroy()
                } catch (_: Exception) {
                }
            }
        }

        val wv: WebView = try {
            WebView(activity)
        } catch (_: Throwable) {
            return
        }
        webView = wv
        try {
            wv.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = false
                allowContentAccess = false
            }
            wv.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val uri = request.url ?: return null
                    if (uri.host != HOST) return null
                    val path = uri.path?.trimStart('/')?.ifEmpty { "index.html" } ?: "index.html"
                    return try {
                        val stream = activity.assets.open("www/$path")
                        val mime = when {
                            path.endsWith(".html") -> "text/html"
                            path.endsWith(".js") -> "application/javascript"
                            path.endsWith(".json") -> "application/json"
                            path.endsWith(".css") -> "text/css"
                            else -> "application/octet-stream"
                        }
                        WebResourceResponse(mime, "utf-8", 200, "OK", emptyMap(), stream)
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            wv.addJavascriptInterface(Bridge { json -> finish(json) }, "LeXueBridge")
            wv.loadUrl("https://$HOST/migrate.html")
            main.postDelayed({ finish(null) }, 8000)
        } catch (_: Throwable) {
            finish(null)
        }
    }
}
