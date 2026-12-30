package com.wordpalace.app.core.sound

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * 答题反馈音效（2.4）：
 * - 正确：清脆的两音「叮」（A5 880Hz → E6 1319Hz，带指数衰减）
 * - 错误：低沉的下降「嘟」（330Hz → 220Hz）
 * 音色由代码合成（不占资源文件），用 AudioTrack 播放；可在「我的 → 学习 → 答题音效」关闭。
 */
object FeedbackSounds {
    private const val PREFS = "lexue_sound"
    private const val K_ENABLED = "enabled"
    private const val SR = 44100

    private var appContext: Context? = null
    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled
    private val executor = Executors.newSingleThreadExecutor()

    private val correctSamples: ShortArray by lazy { buildCorrect() }
    private val wrongSamples: ShortArray by lazy { buildWrong() }

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        _enabled.value = prefs()?.getBoolean(K_ENABLED, true) ?: true
    }

    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
        prefs()?.edit()?.putBoolean(K_ENABLED, enabled)?.apply()
    }

    fun playCorrect(context: Context) {
        if (_enabled.value) play(context.applicationContext, correctSamples)
    }

    fun playWrong(context: Context) {
        if (_enabled.value) play(context.applicationContext, wrongSamples)
    }

    private fun play(context: Context, samples: ShortArray) {
        executor.execute {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    .coerceAtLeast(4096)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SR)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(samples.size * 1000L / SR + 150L)
            } catch (_: Throwable) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun buildCorrect(): ShortArray {
        val total = (SR * 0.42).toInt()
        val out = ShortArray(total)
        addTone(out, startMs = 0, durMs = 130, freq = 880.0, amp = 0.55, decay = 16.0)
        addTone(out, startMs = 95, durMs = 260, freq = 1318.5, amp = 0.5, decay = 9.0)
        return out
    }

    private fun buildWrong(): ShortArray {
        val total = (SR * 0.36).toInt()
        val out = ShortArray(total)
        addTone(out, startMs = 0, durMs = 140, freq = 330.0, amp = 0.5, decay = 11.0)
        addTone(out, startMs = 120, durMs = 220, freq = 220.0, amp = 0.5, decay = 8.0)
        return out
    }

    private fun addTone(
        out: ShortArray,
        startMs: Int,
        durMs: Int,
        freq: Double,
        amp: Double,
        decay: Double,
    ) {
        val start = (SR * startMs / 1000.0).toInt().coerceIn(0, out.size)
        val len = (SR * durMs / 1000.0).toInt().coerceAtMost(out.size - start)
        for (i in 0 until len) {
            val t = i.toDouble() / SR
            // 指数衰减包络 + 5ms 淡入防止爆音
            val attack = (i.toDouble() / (SR * 0.005)).coerceAtMost(1.0)
            val env = attack * exp(-decay * t)
            val v = sin(2.0 * PI * freq * t) * amp * env
            val idx = start + i
            val sum = out[idx].toInt() + (v * 32767.0).toInt()
            out[idx] = sum.coerceIn(-32768, 32767).toShort()
        }
    }
}