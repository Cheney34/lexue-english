package com.wordpalace.app.core.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

/**
 * 全局缓存 Vosk 模型（68MB，加载一次反复用）：首次会把 assets/model-en-us 解包到应用专属外部目录
 * （StorageService.unpack 自带 uuid 版本校验，已解包则直接复用，不重复拷贝）。
 */
object VoskModelCache {
    private val main = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<Pair<(Model) -> Unit, (String) -> Unit>>()

    @Volatile
    private var model: Model? = null
    private var loading = false

    fun get(context: Context, onReady: (Model) -> Unit, onError: (String) -> Unit) {
        model?.let { onReady(it); return }
        queue.addLast(onReady to onError)
        if (loading) return
        loading = true
        try {
            StorageService.unpack(
                context.applicationContext,
                MODEL_ASSET_DIR,
                MODEL_TARGET_DIR,
                StorageService.Callback<Model> { m ->
                    main.post {
                        loading = false
                        model = m
                        drain(m, null)
                    }
                },
                StorageService.Callback<java.io.IOException> { e ->
                    main.post {
                        loading = false
                        drain(null, "离线语音模型解包失败：${e.message ?: "存储不可用"}")
                    }
                },
            )
        } catch (e: Exception) {
            loading = false
            drain(null, "离线语音模型加载失败：${e.message ?: "未知错误"}")
        }
    }

    private fun drain(m: Model?, error: String?) {
        while (queue.isNotEmpty()) {
            val (ok, bad) = queue.removeFirst()
            if (m != null) ok(m) else bad(error ?: "离线语音模型不可用")
        }
    }

    private const val MODEL_ASSET_DIR = "model-en-us"
    private const val MODEL_TARGET_DIR = "vosk-model-en-us"
}

/**
 * Vosk 离线英文语音识别（vosk-model-small-en-us-0.15）：
 * - 完全本地运行，不访问网络（Google 不可用也能跟读评测）
 * - 说话停顿后自动出结果（onResult）；无结果时 8 秒自动停止取最终结果
 * - 回调都在主线程
 */
class VoskSpeechSession(
    context: Context,
    languageTag: String = "en-US",
    private val onPartial: (String) -> Unit = {},
    private val onFinal: (String) -> Unit = {},
    private val onError: (String) -> Unit = {},
) : SpeechSession {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val langOk = languageTag.lowercase().startsWith("en")

    private var service: SpeechService? = null
    private var recognizer: Recognizer? = null
    private var loading = false
    private var finalEmitted = false
    private var released = false

    override fun isAvailable(): Boolean = langOk

    override fun start() {
        if (released) return
        if (!langOk) {
            onError("离线语音识别（Vosk）目前只支持英文；可到「我的 → 语音识别引擎」切换系统或 AI 引擎")
            return
        }
        if (loading) return
        loading = true
        finalEmitted = false
        onPartial("正在加载离线模型…")
        VoskModelCache.get(
            appContext,
            onReady = { m ->
                loading = false
                if (!released) beginListening(m)
            },
            onError = { msg ->
                loading = false
                if (!released) onError(msg)
            },
        )
    }

    private fun stopPrevious() {
        try {
            service?.stop()
        } catch (_: Exception) {
        }
        try {
            service?.shutdown()
        } catch (_: Exception) {
        }
        service = null
        try {
            recognizer?.close()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private fun beginListening(model: Model) {
        stopPrevious()
        try {
            val rec = Recognizer(model, SAMPLE_RATE)
            recognizer = rec
            val svc = SpeechService(rec, SAMPLE_RATE)
            service = svc
            if (svc.startListening(listener)) {
                onPartial("")
                main.removeCallbacks(autoStop)
                main.postDelayed(autoStop, AUTO_STOP_MS)
            } else {
                onError("离线语音识别启动失败，请重试")
            }
        } catch (e: Exception) {
            onError("离线语音识别启动失败：${e.message ?: "麦克风不可用"}")
        }
    }

    private val autoStop = Runnable {
        if (finalEmitted || released) return@Runnable
        try {
            service?.stop()
        } catch (_: Exception) {
        }
    }

    private val listener = object : RecognitionListener {
        override fun onPartialResult(hypothesis: String?) {
            if (finalEmitted || released) return
            val text = jsonField(hypothesis, "partial")
            if (text.isNotEmpty()) onPartial(text)
        }

        override fun onResult(hypothesis: String?) {
            if (finalEmitted || released) return
            val text = jsonField(hypothesis, "text")
            if (text.isNotEmpty()) {
                finalEmitted = true
                main.removeCallbacks(autoStop)
                onFinal(text)
                try {
                    service?.stop()
                } catch (_: Exception) {
                }
            }
        }

        override fun onFinalResult(hypothesis: String?) {
            if (finalEmitted || released) return
            val text = jsonField(hypothesis, "text")
            finalEmitted = true
            main.removeCallbacks(autoStop)
            if (text.isNotEmpty()) onFinal(text) else onError("没听清，再说一次")
        }

        override fun onError(exception: Exception?) {
            if (finalEmitted || released) return
            finalEmitted = true
            main.removeCallbacks(autoStop)
            onError("离线识别出错：${exception?.message ?: "未知错误"}")
        }

        override fun onTimeout() {
            if (finalEmitted || released) return
            onError("没有检测到语音")
        }
    }

    override fun stop() {
        main.removeCallbacks(autoStop)
        if (finalEmitted || released) return
        try {
            service?.stop()
        } catch (_: Exception) {
        }
    }

    override fun destroy() {
        released = true
        main.removeCallbacks(autoStop)
        stopPrevious()
    }

    companion object {
        private const val SAMPLE_RATE = 16000f
        private const val AUTO_STOP_MS = 8000L

        private fun jsonField(json: String?, key: String): String {
            if (json.isNullOrBlank()) return ""
            return try {
                JSONObject(json).optString(key, "").trim()
            } catch (_: Exception) {
                ""
            }
        }
    }
}