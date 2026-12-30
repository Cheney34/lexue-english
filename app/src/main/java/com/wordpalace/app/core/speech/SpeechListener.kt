package com.wordpalace.app.core.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * 系统语音识别（SpeechRecognizer）的轻封装：用于「跟读评测」与「语音转文字」。
 * 所有回调都在主线程；识别不可用（无语音服务/无麦克风权限）时通过 [onError] 给中文原因。
 */
class SpeechListener(
    context: Context,
    private val languageTag: String = "en-US",
    private val onPartial: (String) -> Unit = {},
    private val onFinal: (String) -> Unit = {},
    private val onError: (String) -> Unit = {},
) : SpeechSession {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    override fun isAvailable(): Boolean = try {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    } catch (_: Exception) {
        false
    }

    override fun start() {
        main.post {
            if (!isAvailable()) {
                onError("本机没有可用的语音识别服务")
                return@post
            }
            try {
                if (recognizer == null) {
                    recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).also {
                        it.setRecognitionListener(inner)
                    }
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                }
                recognizer?.startListening(intent)
            } catch (_: Exception) {
                onError("语音识别启动失败")
            }
        }
    }

    override fun stop() {
        main.post {
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {
            }
        }
    }

    override fun destroy() {
        main.post {
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Exception) {
            }
            recognizer = null
        }
    }

    private val inner = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        private fun best(bundle: Bundle?): String =
            bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

        override fun onPartialResults(partialResults: Bundle?) {
            val t = best(partialResults)
            if (t.isNotEmpty()) onPartial(t)
        }

        override fun onResults(results: Bundle?) {
            val t = best(results)
            if (t.isNotEmpty()) onFinal(t) else onError("没听清，再说一次")
        }

        override fun onError(error: Int) {
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "麦克风不可用"
                SpeechRecognizer.ERROR_CLIENT -> "识别被中断"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "需要麦克风权限"
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "语音识别服务网络异常"
                SpeechRecognizer.ERROR_NO_MATCH -> "没听清，再说一次"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "语音识别正忙，稍后再试"
                SpeechRecognizer.ERROR_SERVER -> "语音识别服务出错"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "没有检测到语音"
                else -> "语音识别失败（$error）"
            }
            onError(msg)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}