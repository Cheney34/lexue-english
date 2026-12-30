package com.wordpalace.app.core.speech

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 朗读语音（TTS）引擎：
 * - NATURAL：内置 Piper 神经网络语音 en_US-amy-medium（sherpa-onnx 离线推理，约 79MB），声音更自然，完全离线，默认
 * - SYSTEM：手机自带 TTS 引擎（原实现），体积小但机械感强
 */
enum class TtsEngine(
    val key: String,
    val label: String,
    val desc: String,
) {
    NATURAL(
        key = "natural",
        label = "自然语音（Piper amy 离线模型）",
        desc = "神经网络语音 en_US-amy-medium，更接近真人、完全离线；首次朗读需 1–2 秒加载模型",
    ),
    SYSTEM(
        key = "system",
        label = "系统语音（原 TTS 引擎）",
        desc = "调用手机自带 TTS，占用小但机械感更强；自然语音加载失败时会自动回退到它",
    );

    companion object {
        fun fromKey(key: String?): TtsEngine = entries.firstOrNull { it.key == key } ?: NATURAL
    }
}

/** 朗读语音引擎选择（SharedPreferences("lexue_tts")；默认自然语音） */
object TtsEngineStore {
    private const val PREFS = "lexue_tts"
    private const val K_ENGINE = "engine"

    private var appContext: Context? = null
    private val _state = MutableStateFlow(TtsEngine.NATURAL)
    val state: StateFlow<TtsEngine> = _state

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        _state.value = TtsEngine.fromKey(prefs()?.getString(K_ENGINE, null))
    }

    fun setEngine(engine: TtsEngine) {
        _state.value = engine
        prefs()?.edit()?.putString(K_ENGINE, engine.key)?.apply()
    }

    fun current(): TtsEngine = _state.value
}