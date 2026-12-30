package com.wordpalace.app.core.backup

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** WebDAV 备份配置（SharedPreferences("lexue_backup")；密码只存本机私有存储，不进备份文件） */
data class WebDavConfig(
    val baseUrl: String = "",
    val username: String = "",
    val password: String = "",
    val fileName: String = "lexue-backup.json",
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()

    val fileUrl: String
        get() {
            val base = baseUrl.trim().trimEnd('/')
            val name = fileName.trim().ifEmpty { "lexue-backup.json" }.trimStart('/')
            return if (base.isEmpty()) "" else "$base/$name"
        }
}

object WebDavStore {
    private const val PREFS = "lexue_backup"
    private const val K_URL = "baseUrl"
    private const val K_USER = "username"
    private const val K_PASS = "password"
    private const val K_NAME = "fileName"

    private var appContext: Context? = null
    private val _config = MutableStateFlow(WebDavConfig())
    val config: StateFlow<WebDavConfig> = _config

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val sp = prefs()
        if (sp != null) {
            val d = WebDavConfig()
            _config.value = WebDavConfig(
                baseUrl = sp.getString(K_URL, d.baseUrl) ?: d.baseUrl,
                username = sp.getString(K_USER, d.username) ?: d.username,
                password = sp.getString(K_PASS, d.password) ?: d.password,
                fileName = sp.getString(K_NAME, d.fileName) ?: d.fileName,
            )
        }
    }

    fun save(config: WebDavConfig) {
        val clean = config.copy(
            baseUrl = config.baseUrl.trim(),
            username = config.username.trim(),
            password = config.password.trim(),
            fileName = config.fileName.trim().ifEmpty { "lexue-backup.json" },
        )
        _config.value = clean
        prefs()?.edit()
            ?.putString(K_URL, clean.baseUrl)
            ?.putString(K_USER, clean.username)
            ?.putString(K_PASS, clean.password)
            ?.putString(K_NAME, clean.fileName)
            ?.apply()
    }
}

/** 极简 WebDAV 客户端：PUT 上传 / GET 下载备份文件（Basic 认证，不引入第三方库） */
object WebDavClient {
    suspend fun upload(config: WebDavConfig, json: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val url = URL(config.fileUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Authorization", authHeader(config))
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setFixedLengthStreamingMode(json.toByteArray(Charsets.UTF_8).size)
            }
            try {
                conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            } catch (e: Exception) {
                return@withContext Result.failure(IllegalStateException(friendly(e)))
            }
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                return@withContext Result.failure(IllegalStateException(friendly(e)))
            }
            if (code in 200..299 || code == 201 || code == 204) {
                Result.success("已上传到 WebDAV：${config.fileName}")
            } else {
                Result.failure(IllegalStateException(httpMessage(code)))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(friendly(e)))
        }
    }

    suspend fun download(config: WebDavConfig): Result<String> = withContext(Dispatchers.IO) {
        try {
            val url = URL(config.fileUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Authorization", authHeader(config))
            }
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                return@withContext Result.failure(IllegalStateException(friendly(e)))
            }
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException(httpMessage(code)))
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val sb = StringBuilder()
                val buf = CharArray(8192)
                var total = 0
                while (true) {
                    val n = reader.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > 5_000_000) break
                    sb.append(buf, 0, n)
                }
                sb.toString()
            }
            Result.success(text)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(friendly(e)))
        }
    }

    private fun authHeader(config: WebDavConfig): String {
        val raw = "${config.username}:${config.password}".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
    }

    private fun friendly(e: Exception): String = when (e) {
        is SocketTimeoutException -> "连接超时，请检查 WebDAV 地址或网络"
        is UnknownHostException -> "无法解析域名，请检查 WebDAV 地址"
        else -> "网络请求失败：${e.message?.take(60) ?: e.javaClass.simpleName}"
    }

    private fun httpMessage(code: Int): String = when (code) {
        401 -> "用户名或密码错误（401）"
        403 -> "没有权限访问该 WebDAV 目录（403）"
        404 -> "远端地址或备份文件不存在（404）"
        405 -> "该地址不支持此操作（405），请填 WebDAV 目录地址"
        409 -> "目标目录不存在（409）"
        507 -> "WebDAV 空间不足（507）"
        in 500..599 -> "WebDAV 服务端错误（$code）"
        else -> "WebDAV 请求失败（$code）"
    }
}