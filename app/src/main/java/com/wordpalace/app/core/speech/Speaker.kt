package com.wordpalace.app.core.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * 朗读（单词 / 句子）：
 * - 默认走内置自然语音 [NaturalTts]（Piper en_US-amy-medium，离线神经网络 TTS）
 * - 自然语音加载/合成失败时自动回退到系统 TextToSpeech
 * - 在「我的 → 朗读语音」可切回系统语音
 */
class Speaker(context: Context) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var ready = false
    private var tts: TextToSpeech? = null

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    try {
                        val r = tts?.setLanguage(Locale.US)
                        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                            tts?.setLanguage(Locale.getDefault())
                        }
                        tts?.setSpeechRate(1.0f)
                    } catch (_: Exception) {
                    }
                    ready = true
                }
            }
        } catch (_: Exception) {
            tts = null
        }
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        when (TtsEngineStore.current()) {
            TtsEngine.NATURAL -> {
                NaturalTts.speak(appContext, text, 1.0f) { _ ->
                    main.post { speakWithSystem(text) }
                }
            }

            TtsEngine.SYSTEM -> speakWithSystem(text)
        }
    }

    private fun speakWithSystem(text: String) {
        if (!ready || text.isBlank()) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lexue")
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
    }
}

@Composable
fun rememberSpeaker(): Speaker {
    val context = LocalContext.current
    val speaker = remember { Speaker(context.applicationContext) }
    DisposableEffect(Unit) {
        onDispose { speaker.shutdown() }
    }
    return speaker
}