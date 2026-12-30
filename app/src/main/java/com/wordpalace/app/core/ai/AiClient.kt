package com.wordpalace.app.core.ai

import android.util.Base64

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class AiException(message: String) : Exception(message)

/**
 * OpenAI 兼容的聊天补全客户端（/chat/completions，非流式）。
 * - 只用系统 HttpURLConnection，不引入额外依赖
 * - 请求头带 Authorization: Bearer <key>；key 不写日志、不进异常文案
 */
object AiClient {
    data class Message(val role: String, val content: String)

    suspend fun chat(
        config: AiConfig,
        messages: List<Message>,
        maxTokens: Int = 700,
        temperature: Double = 0.6,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val key = config.apiKey.trim()
            if (key.isEmpty()) return@withContext Result.failure(AiException("尚未配置 AI API Key"))
            if (config.model.isBlank()) return@withContext Result.failure(AiException("尚未填写模型名称"))
            val endpoint = config.endpoint
            val url = try {
                URL(endpoint)
            } catch (_: MalformedURLException) {
                return@withContext Result.failure(AiException("Base URL 格式不正确：$endpoint"))
            }
            val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $key")
            }
            val body = JSONObject()
                .put("model", config.model.trim())
                .put("temperature", temperature)
                .put("max_tokens", maxTokens)
                .put("stream", false)
            val arr = JSONArray()
            for (m in messages) arr.put(JSONObject().put("role", m.role).put("content", m.content))
            body.put("messages", arr)
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            } catch (e: IOException) {
                return@withContext Result.failure(AiException(friendly(e)))
            }
            val code = try {
                conn.responseCode
            } catch (e: IOException) {
                return@withContext Result.failure(AiException(friendly(e)))
            }
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = try {
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            } catch (_: Exception) {
                ""
            }
            if (code !in 200..299) {
                val detail = extractError(text)
                val msg = httpMessage(code) + if (detail.isNotEmpty()) "：$detail" else ""
                Result.failure(AiException(msg))
            } else {
                val content = try {
                    JSONObject(text)
                        .optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content", "")
                        ?.trim()
                        .orEmpty()
                } catch (_: Exception) {
                    ""
                }
                if (content.isEmpty()) {
                    Result.failure(AiException("AI 返回内容为空，请检查模型是否支持对话接口"))
                } else {
                    Result.success(content)
                }
            }
        } catch (e: Exception) {
            Result.failure(AiException(e.message?.take(120) ?: "请求失败"))
        }
    }

    /** 2.9：视觉识图（OpenAI 兼容多模态 /chat/completions，content 数组传 data URL 图片），用于手写 OCR */
    suspend fun chatVision(
        config: AiConfig,
        prompt: String,
        imageBytes: ByteArray,
        mime: String = "image/jpeg",
        maxTokens: Int = 1500,
        temperature: Double = 0.2,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val key = config.apiKey.trim()
            if (key.isEmpty()) return@withContext Result.failure(AiException("尚未配置 AI API Key"))
            if (config.model.isBlank()) return@withContext Result.failure(AiException("尚未填写模型名称"))
            val url = try {
                URL(config.endpoint)
            } catch (_: MalformedURLException) {
                return@withContext Result.failure(AiException("Base URL 格式不正确：${config.endpoint}"))
            }
            val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 90_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $key")
            }
            val dataUrl = "data:$mime;base64," + Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val content = JSONArray()
                .put(JSONObject().put("type", "text").put("text", prompt))
                .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", dataUrl)))
            val msg = JSONObject().put("role", "user").put("content", content)
            val body = JSONObject()
                .put("model", config.model.trim())
                .put("temperature", temperature)
                .put("max_tokens", maxTokens)
                .put("stream", false)
                .put("messages", JSONArray().put(msg))
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            } catch (e: IOException) {
                return@withContext Result.failure(AiException(friendly(e)))
            }
            val code = try {
                conn.responseCode
            } catch (e: IOException) {
                return@withContext Result.failure(AiException(friendly(e)))
            }
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = try {
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            } catch (_: Exception) {
                ""
            }
            if (code !in 200..299) {
                val detail = extractError(text)
                Result.failure(AiException(httpMessage(code) + if (detail.isNotEmpty()) "：$detail" else ""))
            } else {
                val out = try {
                    JSONObject(text).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                        ?.optString("content", "")?.trim().orEmpty()
                } catch (_: Exception) {
                    ""
                }
                if (out.isEmpty()) Result.failure(AiException("AI 返回内容为空，可能该模型不支持图片输入")) else Result.success(out)
            }
        } catch (e: Exception) {
            Result.failure(AiException(e.message?.take(120) ?: "请求失败"))
        }
    }

    private fun extractError(body: String): String {
        if (body.isBlank()) return ""
        return try {
            val o = JSONObject(body)
            val err = o.optJSONObject("error")
            val m = err?.optString("message", "")?.ifEmpty { null }
                ?: o.optString("message", "").ifEmpty { null }
                ?: o.optString("detail", "").ifEmpty { null }
                ?: ""
            m.replace("\n", " ").take(140)
        } catch (_: Exception) {
            body.replace("\n", " ").take(100)
        }
    }

    private fun httpMessage(code: Int): String = when (code) {
        400 -> "请求参数有误（400）"
        401 -> "API Key 无效或未授权（401）"
        403 -> "没有权限访问该模型（403）"
        404 -> "接口地址或模型不存在（404），请检查 Base URL 与模型名"
        429 -> "请求太频繁或额度不足（429）"
        in 500..599 -> "AI 服务暂时不可用（$code）"
        else -> "请求失败（$code）"
    }

    private fun friendly(e: Exception): String = when (e) {
        is SocketTimeoutException -> "请求超时，请检查网络或稍后再试"
        is UnknownHostException -> "无法解析域名，请检查 Base URL 或网络"
        is SSLException -> "HTTPS 连接失败（${e.message?.take(60) ?: "证书/协议错误"}）"
        else -> "网络请求失败：${e.message?.take(100) ?: e.javaClass.simpleName}"
    }
}