package com.wordpalace.app.core.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/**
 * 自然语音（Piper en_US-amy-medium，sherpa-onnx 离线推理）：
 * - 模型随 APK 打包：assets/tts-model-en-us/{en_US-amy-medium.onnx, tokens.txt, espeak-ng-data/}
 * - 首次使用把 espeak-ng-data 复制到应用专属外部目录（sherpa-onnx 的 phonemizer 需要真实文件路径），
 *   onnx 与 tokens 由 AssetManager 直接读取
 * - 模型在后台线程惰性加载并常驻；合成结果用 AudioTrack（静态模式）播放；失败时回调让 Speaker 回退系统 TTS
 */
object NaturalTts {
    private const val MODEL_ASSET_DIR = "tts-model-en-us"
    private const val MODEL_FILE = "en_US-amy-medium.onnx"
    private const val TARGET_DIR = "tts-model-en-us"

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var tts: OfflineTts? = null

    @Volatile
    private var currentTrack: AudioTrack? = null

    fun speak(
        context: Context,
        text: String,
        speed: Float = 1.0f,
        onError: ((String) -> Unit)? = null,
    ) {
        val t = text.trim()
        if (t.isEmpty()) return
        val app = context.applicationContext
        executor.execute {
            try {
                val engine = ensureEngine(app)
                val audio = engine.generate(t, 0, speed)
                val samples = audio.samples
                if (samples == null || samples.isEmpty()) throw IllegalStateException("语音合成结果为空")
                playPcm(samples, audio.sampleRate)
            } catch (e: Throwable) {
                main.post { onError?.invoke(e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    /** 预加载模型（进入设置试听 / 首次朗读时调用，减少第一次朗读的等待） */
    fun warmUp(context: Context) {
        val app = context.applicationContext
        executor.execute {
            try {
                ensureEngine(app)
            } catch (_: Throwable) {
            }
        }
    }

    @Synchronized
    private fun ensureEngine(context: Context): OfflineTts {
        tts?.let { return it }
        val dataRoot = context.getExternalFilesDir(null) ?: context.filesDir
        val dataDir = File(dataRoot, "$TARGET_DIR/espeak-ng-data")
        val marker = File(dataRoot, "$TARGET_DIR/.lexue_tts_v1")
        if (!marker.exists() || !File(dataDir, "phontab").exists()) {
            if (dataDir.exists()) dataDir.deleteRecursively()
            copyAssetDir(context, "$MODEL_ASSET_DIR/espeak-ng-data", dataDir)
            try {
                marker.parentFile?.mkdirs()
                marker.writeText("1")
            } catch (_: Exception) {
            }
        }
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = "$MODEL_ASSET_DIR/$MODEL_FILE",
                    lexicon = "",
                    tokens = "$MODEL_ASSET_DIR/tokens.txt",
                    dataDir = dataDir.absolutePath,
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu",
            ),
            maxNumSentences = 1,
            silenceScale = 0.2f,
        )
        val engine = OfflineTts(assetManager = context.assets, config = config)
        tts = engine
        return engine
    }

    private fun playPcm(samples: FloatArray, sampleRate: Int) {
        val old = currentTrack
        currentTrack = null
        try {
            old?.pause()
            old?.flush()
            old?.release()
        } catch (_: Exception) {
        }
        val pcm = ShortArray(samples.size) { i ->
            (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        currentTrack = track
        track.play()
        val durationMs = pcm.size.toLong() * 1000L / sampleRate + 600L
        main.postDelayed({
            if (currentTrack === track) {
                currentTrack = null
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                try {
                    track.release()
                } catch (_: Exception) {
                }
            }
        }, durationMs)
    }

    private fun copyAssetDir(context: Context, assetPath: String, target: File) {
        val assets = context.assets
        val children = assets.list(assetPath) ?: emptyArray()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output, 64 * 1024) }
            }
        } else {
            target.mkdirs()
            for (child in children) {
                copyAssetDir(context, "$assetPath/$child", File(target, child))
            }
        }
    }
}