package com.wordpalace.app.core.speech

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.wordpalace.app.core.ai.AiAudioTranscription
import com.wordpalace.app.core.ai.AiConfig
import com.wordpalace.app.core.ai.AiConfigStore
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * AI 语音转文字引擎（OpenAI 兼容 /audio/transcriptions）：
 * AudioRecord 16kHz 单声道 PCM → 简易端点检测（说话后静音 0.8s 停止，最长 12s）→ 封装 WAV → 上传 → 取 text。
 * 中英文都支持（language 参数取 languageTag 的前两位，如 en / zh）。
 */
class AiSpeechSession(
    context: Context,
    languageTag: String = "en-US",
    private val onPartial: (String) -> Unit = {},
    private val onFinal: (String) -> Unit = {},
    private val onError: (String) -> Unit = {},
) : SpeechSession {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val language = languageTag.substringBefore('-').lowercase().ifEmpty { "en" }
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var cancelled = false

    @Volatile
    private var destroyed = false

    @Volatile
    private var recorder: AudioRecord? = null

    /** 权限由 UI 先申请；配置/权限错误在 start() 里给出中文原因 */
    override fun isAvailable(): Boolean = true

    override fun start() {
        if (destroyed) return
        val cfg = AiConfigStore.config.value
        if (!cfg.isTranscriptionConfigured) {
            onError("AI 语音转文字未配置：请到「我的 → AI 接口设置」填写 API Key 与语音模型（如 whisper-1）")
            return
        }
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onError("需要麦克风权限")
            return
        }
        cancelled = false
        executor.execute { recordAndTranscribe(cfg) }
    }

    private fun recordAndTranscribe(cfg: AiConfig) {
        var rec: AudioRecord? = null
        try {
            val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val bufSize = maxOf(minBuf, SAMPLE_RATE / 5 * 2) * 2
            rec = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufSize,
            )
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                postError("麦克风初始化失败")
                return
            }
            recorder = rec
            rec.startRecording()
            postPartial("")
            val pcm = ByteArrayOutputStream()
            val buf = ShortArray(SAMPLE_RATE / 10) // 100ms 一块
            var totalMs = 0
            var speechStartMs = -1
            var lastVoiceMs = 0
            while (!cancelled && !destroyed) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) break
                var peak = 0
                for (i in 0 until n) {
                    val v = abs(buf[i].toInt())
                    if (v > peak) peak = v
                    pcm.write(buf[i].toInt() and 0xFF)
                    pcm.write((buf[i].toInt() shr 8) and 0xFF)
                }
                val chunkMs = n * 1000 / SAMPLE_RATE
                totalMs += chunkMs
                if (peak > SPEECH_PEAK) {
                    if (speechStartMs < 0) speechStartMs = totalMs
                    lastVoiceMs = totalMs
                }
                if (speechStartMs >= 0 && totalMs - lastVoiceMs >= SILENCE_MS) break
                if (speechStartMs < 0 && totalMs >= NO_SPEECH_MS) break
                if (totalMs >= MAX_RECORD_MS) break
            }
            try {
                rec.stop()
            } catch (_: Exception) {
            }
            rec.release()
            recorder = null
            if (destroyed || cancelled) return
            if (speechStartMs < 0 || pcm.size() < 3200) {
                postError("没有检测到语音，再试一次")
                return
            }
            postPartial("正在上传 AI 识别…")
            val wav = wavBytes(pcm.toByteArray(), SAMPLE_RATE)
            val res = runBlocking { AiAudioTranscription.transcribe(cfg, wav, language) }
            if (destroyed || cancelled) return
            res.fold(
                onSuccess = { text -> main.post { if (!destroyed) onFinal(text) } },
                onFailure = { e -> postError(e.message ?: "AI 语音识别失败") },
            )
        } catch (e: Exception) {
            try {
                rec?.release()
            } catch (_: Exception) {
            }
            recorder = null
            if (!destroyed && !cancelled) postError("录音失败：${e.message ?: "未知错误"}")
        }
    }

    private fun postPartial(text: String) {
        if (!destroyed && !cancelled) main.post { if (!destroyed && !cancelled) onPartial(text) }
    }

    private fun postError(msg: String) {
        if (!destroyed && !cancelled) main.post { if (!destroyed && !cancelled) onError(msg) }
    }

    override fun stop() {
        cancelled = true
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
    }

    override fun destroy() {
        destroyed = true
        cancelled = true
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        executor.shutdownNow()
    }

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val SPEECH_PEAK = 1200    // PCM16 振幅阈值（约 -28 dBFS）
        private const val SILENCE_MS = 800      // 说完后的静音时长
        private const val NO_SPEECH_MS = 5000   // 一直没检测到说话就结束
        private const val MAX_RECORD_MS = 12000

        /** 16-bit mono PCM → 标准 WAV 文件字节（44 字节头 + 数据） */
        fun wavBytes(pcm: ByteArray, sampleRate: Int): ByteArray {
            val out = ByteArrayOutputStream(pcm.size + 44)
            fun le32(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF)
                out.write((v shr 24) and 0xFF)
            }
            fun le16(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
            }
            out.write("RIFF".toByteArray(Charsets.US_ASCII))
            le32(36 + pcm.size)
            out.write("WAVE".toByteArray(Charsets.US_ASCII))
            out.write("fmt ".toByteArray(Charsets.US_ASCII))
            le32(16)
            le16(1)                       // PCM
            le16(1)                       // mono
            le32(sampleRate)
            le32(sampleRate * 2)          // byte rate
            le16(2)                       // block align
            le16(16)                      // bits per sample
            out.write("data".toByteArray(Charsets.US_ASCII))
            le32(pcm.size)
            out.write(pcm)
            return out.toByteArray()
        }
    }
}