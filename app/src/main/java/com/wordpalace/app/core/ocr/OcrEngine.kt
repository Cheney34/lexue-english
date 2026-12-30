package com.wordpalace.app.core.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.FileOutputStream

/**
 * 离线 OCR（复用仓库已有 Tesseract 4.9 / libs/tesseract4android.jar + assets/tessdata/eng.traineddata）：
 * - 首次使用把 eng.traineddata 复制到 filesDir/tessdata
 * - 合并模型 eng+chi_sim（tessdata_fast，约 6.5MB）：识别英文 / 中文 / 数字印刷体
 * - 图片从相册 content:// 读取 → 采样缩小到最长边 2000px；调用方需在 IO 线程执行
 */
object OcrEngine {
    private const val LANG = "eng+chi_sim"
    private val LANG_FILES = listOf("eng", "chi_sim")
    private var api: TessBaseAPI? = null

    @Synchronized
    fun recognize(context: Context, uri: Uri): Result<String> {
        val app = context.applicationContext
        var bmp: Bitmap? = null
        return try {
            bmp = loadBitmap(app, uri) ?: return Result.failure(IllegalStateException("无法读取这张图片"))
            val engine = ensureEngine(app)
            engine.setImage(bmp)
            val text = engine.getUTF8Text() ?: ""
            try {
                engine.clear()
            } catch (_: Exception) {
            }
            Result.success(text.trim())
        } catch (e: Throwable) {
            Result.failure(IllegalStateException(e.message ?: "OCR 识别失败"))
        } finally {
            try {
                bmp?.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private fun ensureEngine(context: Context): TessBaseAPI {
        api?.let { return it }
        val dataDir = context.filesDir
        for (lang in LANG_FILES) {
            val target = File(File(dataDir, "tessdata"), "$lang.traineddata")
            if (!target.exists() || target.length() < 1024) {
                target.parentFile?.mkdirs()
                context.assets.open("tessdata/$lang.traineddata").use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output, 64 * 1024) }
                }
            }
        }
        val engine = TessBaseAPI()
        val ok = engine.init(dataDir.absolutePath, LANG)
        if (!ok) {
            try {
                engine.recycle()
            } catch (_: Exception) {
            }
            throw IllegalStateException("OCR 引擎初始化失败")
        }
        engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
        engine.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST, "")
        api = engine
        return engine
    }

    private fun loadBitmap(context: Context, uri: Uri): Bitmap? {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val longer = maxOf(bounds.outWidth, bounds.outHeight)
        while (longer / sample > 4000) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val maxEdge = 2000
        val edge = maxOf(decoded.width, decoded.height)
        if (edge <= maxEdge) return decoded
        val scale = maxEdge.toFloat() / edge
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}