package com.wordpalace.app.core.speech

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 语音转文字 / 跟读评测的识别引擎：
 * - OFFLINE：内置 Vosk 英文离线模型（assets/model-en-us，无需联网，默认）
 * - SYSTEM：系统 SpeechRecognizer（多数手机走 Google 语音服务，国行网络下可能不可用）
 * - AI：录音后上传到个人 AI API 的 OpenAI 兼容 /audio/transcriptions（Whisper 等）
 */
enum class SpeechEngine(
    val key: String,
    val label: String,
    val desc: String,
) {
    OFFLINE(
        key = "offline",
        label = "离线引擎（Vosk）",
        desc = "内置英文离线模型，完全无需联网；跟读评测推荐（中文语音笔记不适用）",
    ),
    SYSTEM(
        key = "system",
        label = "系统引擎",
        desc = "调用手机系统语音识别服务（常见为 Google，连不上 Google 时会失败）",
    ),
    AI(
        key = "ai",
        label = "AI 语音转文字（OpenAI 兼容）",
        desc = "录音后上传到你配置的 /audio/transcriptions 接口（如 whisper-1），中英文都可以",
    );

    companion object {
        fun fromKey(key: String?): SpeechEngine = entries.firstOrNull { it.key == key } ?: OFFLINE
    }
}

/** 语音识别引擎选择（SharedPreferences("lexue_stt")；默认离线 Vosk，避免依赖 Google） */
object SpeechEngineStore {
    private const val PREFS = "lexue_stt"
    private const val K_ENGINE = "engine"

    private var appContext: Context? = null
    private val _state = MutableStateFlow(SpeechEngine.OFFLINE)
    val state: StateFlow<SpeechEngine> = _state

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        _state.value = SpeechEngine.fromKey(prefs()?.getString(K_ENGINE, null))
    }

    fun setEngine(engine: SpeechEngine) {
        _state.value = engine
        prefs()?.edit()?.putString(K_ENGINE, engine.key)?.apply()
    }

    fun current(): SpeechEngine = _state.value
}