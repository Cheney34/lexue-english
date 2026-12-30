package com.wordpalace.app.core.speech

import android.content.Context
import com.wordpalace.app.core.ai.AiConfigStore

/** 语音识别会话的统一接口（三种引擎共用：离线 Vosk / 系统 SpeechRecognizer / AI 语音转文字） */
interface SpeechSession {
    fun isAvailable(): Boolean
    fun start()
    fun stop()
    fun destroy()
}

/**
 * 语音识别会话工厂：按「我的 → 语音识别引擎」的设置创建对应实现。
 * 离线 Vosk 只内置英文模型：需要中文识别（如中文语音笔记）时，配置了 AI 就自动用 AI 引擎，否则退回系统引擎。
 */
object SpeechSessionFactory {
    fun effectiveEngine(languageTag: String, aiConfigured: Boolean): SpeechEngine {
        val selected = SpeechEngineStore.current()
        if (selected == SpeechEngine.OFFLINE && !languageTag.lowercase().startsWith("en")) {
            return if (aiConfigured) SpeechEngine.AI else SpeechEngine.SYSTEM
        }
        return selected
    }

    fun create(
        context: Context,
        languageTag: String,
        onPartial: (String) -> Unit = {},
        onFinal: (String) -> Unit = {},
        onError: (String) -> Unit = {},
    ): SpeechSession {
        val engine = effectiveEngine(languageTag, AiConfigStore.config.value.isTranscriptionConfigured)
        return when (engine) {
            SpeechEngine.OFFLINE -> VoskSpeechSession(context, languageTag, onPartial, onFinal, onError)
            SpeechEngine.SYSTEM -> SpeechListener(context, languageTag, onPartial, onFinal, onError)
            SpeechEngine.AI -> AiSpeechSession(context, languageTag, onPartial, onFinal, onError)
        }
    }
}