package com.wordpalace.app.core.ai

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 个人 AI API 配置（OpenAI 兼容接口） */
data class AiConfig(
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val model: String = "gpt-4o-mini",
    val sttModel: String = "whisper-1",
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()

    /** 语音转文字（/audio/transcriptions）是否可用：至少要有 Key、Base URL 与语音模型名 */
    val isTranscriptionConfigured: Boolean
        get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && sttModel.isNotBlank()

    val endpoint: String get() = endpointFor(baseUrl)

    /** 语音转文字接口地址（由 Base URL 推导：/chat/completions → /audio/transcriptions） */
    val transcriptionEndpoint: String get() = transcriptionEndpointFor(baseUrl)

    companion object {
        /**
         * 把用户填写的 Base URL 归一成 /chat/completions 完整地址：
         * - 已是完整地址（以 /chat/completions 结尾）→ 原样使用
         * - 以 /v1（或 /v1/）结尾 → 追加 /chat/completions
         * - 其它（如 https://api.deepseek.com）→ 追加 /v1/chat/completions
         */
        fun endpointFor(baseUrl: String): String {
            val b = baseUrl.trim().trimEnd('/')
            if (b.isEmpty()) return ""
            return when {
                b.endsWith("/chat/completions") -> b
                b.endsWith("/v1") -> "$b/chat/completions"
                else -> "$b/v1/chat/completions"
            }
        }

        /** 与 [endpointFor] 同一套规则推导 /audio/transcriptions 地址 */
        fun transcriptionEndpointFor(baseUrl: String): String {
            val b = baseUrl.trim().trimEnd('/')
            if (b.isEmpty()) return ""
            return when {
                b.endsWith("/chat/completions") -> b.removeSuffix("/chat/completions") + "/audio/transcriptions"
                b.endsWith("/v1") -> "$b/audio/transcriptions"
                else -> "$b/v1/audio/transcriptions"
            }
        }
    }
}

/**
 * AI 配置存储：SharedPreferences("lexue_ai")，私有目录、不进日志、不随备份导出。
 * 首次由 LeXueActivity 调用 [init]。
 */
object AiConfigStore {
    private const val PREFS = "lexue_ai"
    private const val K_BASE = "baseUrl"
    private const val K_KEY = "apiKey"
    private const val K_MODEL = "model"
    private const val K_STT_MODEL = "sttModel"

    private var appContext: Context? = null

    private val _config = MutableStateFlow(AiConfig())
    val config: StateFlow<AiConfig> = _config

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        _config.value = read()
    }

    private fun read(): AiConfig {
        val sp = prefs() ?: return AiConfig()
        val d = AiConfig()
        return AiConfig(
            baseUrl = sp.getString(K_BASE, d.baseUrl)?.ifBlank { d.baseUrl } ?: d.baseUrl,
            apiKey = sp.getString(K_KEY, "") ?: "",
            model = sp.getString(K_MODEL, d.model)?.ifBlank { d.model } ?: d.model,
            sttModel = sp.getString(K_STT_MODEL, d.sttModel)?.ifBlank { d.sttModel } ?: d.sttModel,
        )
    }

    fun save(config: AiConfig) {
        val clean = AiConfig(
            baseUrl = config.baseUrl.trim().ifEmpty { AiConfig().baseUrl },
            apiKey = config.apiKey.trim(),
            model = config.model.trim().ifEmpty { AiConfig().model },
            sttModel = config.sttModel.trim().ifEmpty { AiConfig().sttModel },
        )
        _config.value = clean
        prefs()?.edit()
            ?.putString(K_BASE, clean.baseUrl)
            ?.putString(K_KEY, clean.apiKey)
            ?.putString(K_MODEL, clean.model)
            ?.putString(K_STT_MODEL, clean.sttModel)
            ?.apply()
    }

    /** 脱敏展示：sk-…abcd */
    fun maskKey(key: String): String {
        val k = key.trim()
        if (k.isEmpty()) return "未设置"
        if (k.length <= 8) return "•".repeat(k.length)
        return k.take(4) + "…" + k.takeLast(4)
    }
}