package com.wordpalace.app.core.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * OpenAI 兼容语音转文字客户端：multipart/form-data 上传 WAV 到 /audio/transcriptions，读取 {"text": "..."}。
 * 兼容 OpenAI whisper-1、Groq whisper、硅基流动 SenseVoice 等相同协议的接口（是否支持取决于服务商）。
 */
object AiAudioTranscription {
    suspend fun transcribe(
        config: AiConfig,
        wav: ByteArray,
        language: String? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val key = config.apiKey.trim()
            if (key.isEmpty()) return@withContext Result.failure(AiException("尚未配置 AI API Key"))
            if (config.sttModel.isBlank()) {
                return@withContext Result.failure(AiException("尚未填写语音转文字模型（例如 whisper-1）"))
            }
            val endpoint = config.transcriptionEndpoint
            val url = try {
                URL(endpoint)
            } catch (_: Exception) {
                return@withContext Result.failure(AiException("Base URL 格式不正确：$endpoint"))
            }
            val boundary = "----LexueAudio" + System.currentTimeMillis()
            val body = ByteArrayOutputStream()
            fun text(s: String) = body.write(s.toByteArray(Charsets.UTF_8))
            fun field(name: String, value: String) {
                text("--$boundary\r\n")
                text("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                text(value)
                text("\r\n")
            }
            field("model", config.sttModel.trim())
            field("response_format", "json")
            if (!language.isNullOrBlank()) field("language", language)
            text("--$boundary\r\n")
            text("Content-Disposition: form-data; name=\"file\"; filename=\"speech.wav\"\r\n")
            text("Content-Type: audio/wav\r\n\r\n")
            body.write(wav)
            text("\r\n--$boundary--\r\n")
            val bytes = body.toByteArray()

            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $key")
                setFixedLengthStreamingMode(bytes.size)
            }
            try {
                conn.outputStream.use { it.write(bytes) }
            } catch (e: IOException) {
                return@withContext Result.failure(AiException(friendly(e)))
            }
            val code = try {
                conn.responseCode
            } catch (e: IOException) {
                return@withContext Result.failure(AiException(friendly(e)))
            }
            val resp = try {
                (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            } catch (_: Exception) {
                ""
            }
            if (code !in 200..299) {
                val detail = extractError(resp)
                val base = when (code) {
                    401 -> "API Key 无效或未授权（401）"
                    404 -> "语音转文字接口不存在（404），该服务商可能不支持 /audio/transcriptions"
                    415 -> "音频格式不被接受（415）"
                    429 -> "请求太频繁或额度不足（429）"
                    in 500..599 -> "AI 服务暂时不可用（$code）"
                    else -> "语音识别请求失败（$code）"
                }
                Result.failure(AiException(base + if (detail.isNotEmpty()) "：$detail" else ""))
            } else {
                val text = try {
                    JSONObject(resp).optString("text", "").trim()
                } catch (_: Exception) {
                    ""
                }
                if (text.isEmpty()) Result.failure(AiException("语音识别返回为空")) else Result.success(text)
            }
        } catch (e: Exception) {
            Result.failure(AiException(e.message?.take(100) ?: "语音识别请求失败"))
        }
    }

    private fun extractError(body: String): String {
        if (body.isBlank()) return ""
        return try {
            val o = JSONObject(body)
            val err = o.optJSONObject("error")
            val m = err?.optString("message", "")?.ifEmpty { null }
                ?: o.optString("message", "").ifEmpty { null }
                ?: ""
            m.replace("\n", " ").take(120)
        } catch (_: Exception) {
            body.replace("\n", " ").take(80)
        }
    }

    private fun friendly(e: Exception): String = when (e) {
        is SocketTimeoutException -> "请求超时，请检查网络"
        is UnknownHostException -> "无法解析域名，请检查 Base URL 或网络"
        else -> "网络请求失败：${e.message?.take(80) ?: e.javaClass.simpleName}"
    }
}