package com.wordpalace.app.core.translate

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class FreeTranslation(val text: String, val provider: String)

/**
 * 免费翻译引擎（2.6）：不依赖个人 AI API，按顺序尝试多个免费翻译源，任一成功即返回：
 *   1. 微软翻译（Edge 浏览器内置翻译的免费接口：先取临时 JWT，再调用 Translator v3）
 *   2. 有道翻译（legacy 免费接口）
 *   3. MyMemory（免密钥，国内可用，单次约 500 字节）
 *   4. Google gtx（免密钥，国内通常不可达，仅作最后兜底）
 * 所有请求走原生 HttpURLConnection，不引入第三方库，不保存任何凭据（微软 JWT 仅进程内缓存）。
 */
object FreeTranslate {

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36 Edg/122.0"

    data class Provider(val name: String, val block: suspend (String, String) -> Result<String>)

    private val providers: List<Provider> = listOf(
        Provider("微软翻译") { text, to -> microsoft(text, to) },
        Provider("有道翻译") { text, _ -> youdao(text) },
        Provider("MyMemory") { text, to -> myMemory(text, to) },
        Provider("Google 翻译") { text, to -> google(text, to) },
    )

    /** 按顺序尝试所有免费翻译源；全部失败时返回每个源的失败原因 */
    suspend fun translate(text: String, to: String = "zh-Hans"): Result<FreeTranslation> = withContext(Dispatchers.IO) {
        val source = text.trim()
        if (source.isEmpty()) return@withContext Result.failure(IllegalStateException("没有可翻译的内容"))
        val errors = ArrayList<String>()
        for (p in providers) {
            val res = try {
                p.block(source, to)
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.message ?: e.javaClass.simpleName))
            }
            res.fold(
                onSuccess = { return@withContext Result.success(FreeTranslation(it, p.name)) },
                onFailure = { errors.add("${p.name}：${it.message?.take(40) ?: "失败"}") },
            )
        }
        Result.failure(IllegalStateException("免费翻译源都不可用（${errors.joinToString("；")}）"))
    }

    // ------------------------------------------------------------------ 微软翻译

    @Volatile
    private var msToken: String? = null

    private suspend fun microsoft(text: String, to: String): Result<String> {
        var token = msToken ?: fetchMicrosoftToken().getOrElse { return Result.failure(it) }
        var res = microsoftChunks(text, to, token)
        if (res.isFailure) {
            // token 可能过期：强制刷新一次再试
            msToken = null
            token = fetchMicrosoftToken().getOrElse { return Result.failure(it) }
            res = microsoftChunks(text, to, token)
        }
        return res
    }

    private suspend fun fetchMicrosoftToken(): Result<String> {
        val (code, body) = try {
            httpGet("https://edge.microsoft.com/translate/auth", mapOf("Accept" to "*/*"))
        } catch (e: Exception) {
            return Result.failure(IllegalStateException(netErr(e)))
        }
        if (code !in 200..299) return Result.failure(IllegalStateException("获取令牌 HTTP $code"))
        val t = body.trim()
        if (t.length < 40 || t.startsWith("<")) return Result.failure(IllegalStateException("令牌无效"))
        msToken = t
        return Result.success(t)
    }

    private suspend fun microsoftChunks(text: String, to: String, token: String): Result<String> {
        val tl = if (to == "zh-Hans" || to == "zh-CN") "zh-Hans" else to
        val url = "https://api-edge.cognitive.microsofttranslator.com/translate?api-version=3.0&to=$tl"
        return translateParagraphs(text, 900) { chunk ->
            val payload = "[{\"Text\":\"" + escapeJson(chunk) + "\"}]"
            val (code, body) = try {
                httpPostJson(url, payload, mapOf("Authorization" to "Bearer $token"))
            } catch (e: Exception) {
                return@translateParagraphs Result.failure(IllegalStateException(netErr(e)))
            }
            if (code !in 200..299) return@translateParagraphs Result.failure(IllegalStateException("HTTP $code"))
            try {
                Result.success(parseMicrosoft(body))
            } catch (e: Exception) {
                Result.failure(IllegalStateException("解析失败"))
            }
        }
    }

    fun parseMicrosoft(body: String): String {
        val out = StringBuilder()
        for (m in Regex("\"translations\"\\s*:\\s*\\[\\s*\\{\\s*\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(body)) {
            out.append(unescapeJson(m.groupValues[1]))
        }
        val s = out.toString().trim()
        if (s.isEmpty()) throw IllegalStateException("empty")
        return s
    }

    // ------------------------------------------------------------------ 有道翻译

    private suspend fun youdao(text: String): Result<String> {
        val url = "https://fanyi.youdao.com/translate?&doctype=json&type=AUTO"
        return translateParagraphs(text, 1000) { chunk ->
            val form = "i=" + URLEncoder.encode(chunk, "UTF-8")
            val (code, body) = try {
                httpPostForm(url, form)
            } catch (e: Exception) {
                return@translateParagraphs Result.failure(IllegalStateException(netErr(e)))
            }
            if (code !in 200..299) return@translateParagraphs Result.failure(IllegalStateException("HTTP $code"))
            try {
                Result.success(parseYoudao(body))
            } catch (e: Exception) {
                Result.failure(IllegalStateException("解析失败"))
            }
        }
    }

    fun parseYoudao(body: String): String {
        val code = Regex("\"errorCode\"\\s*:\\s*(-?\\d+)").find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (code != 0) throw IllegalStateException("errorCode")
        val targets = Regex("\"tgt\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(body)
            .map { unescapeJson(it.groupValues[1]).trim() }
            .filter { it.isNotEmpty() }
            .toList()
        val s = targets.joinToString(" ").trim()
        if (s.isEmpty()) throw IllegalStateException("empty")
        return s
    }

    // ------------------------------------------------------------------ MyMemory

    private suspend fun myMemory(text: String, to: String): Result<String> {
        val pair = if (to == "zh-Hans" || to == "zh-CN") "en|zh-CN" else "en|$to"
        return translateParagraphs(text, 400) { chunk ->
            val url = "https://api.mymemory.translated.net/get?q=" + URLEncoder.encode(chunk, "UTF-8") + "&langpair=" + pair
            val (code, body) = try {
                httpGet(url)
            } catch (e: Exception) {
                return@translateParagraphs Result.failure(IllegalStateException(netErr(e)))
            }
            if (code !in 200..299) return@translateParagraphs Result.failure(IllegalStateException("HTTP $code"))
            try {
                Result.success(parseMyMemory(body, chunk))
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.message?.take(30) ?: "解析失败"))
            }
        }
    }

    fun parseMyMemory(body: String, source: String): String {
        if (Regex("\"quotaFinished\"\\s*:\\s*true").containsMatchIn(body)) throw IllegalStateException("今日免费额度用完")
        val st = Regex("\"responseStatus\"\\s*:\\s*(\\d+)").find(body)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 200
        if (st >= 400) throw IllegalStateException("responseStatus $st")
        val m = Regex("\"translatedText\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(body)
            ?: throw IllegalStateException("空译文")
        val zh = unescapeJson(m.groupValues[1]).trim()
        if (zh.isEmpty()) throw IllegalStateException("空译文")
        val upper = zh.uppercase()
        if (upper.startsWith("MYMEMORY WARNING") || upper.startsWith("NO QUERY") || upper.startsWith("PLEASE SELECT") || upper.startsWith("QUERY LENGTH")) {
            throw IllegalStateException("额度或参数受限")
        }
        if (zh.equals(source.trim(), ignoreCase = true)) throw IllegalStateException("返回原文")
        return zh
    }

    // ------------------------------------------------------------------ Google gtx

    private suspend fun google(text: String, to: String): Result<String> {
        val tl = when (to) {
            "zh-Hans", "zh-CN" -> "zh-CN"
            "zh-Hant" -> "zh-TW"
            else -> to
        }
        return translateParagraphs(text, 1000) { chunk ->
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$tl&dt=t&q=" +
                URLEncoder.encode(chunk, "UTF-8")
            val (code, body) = try {
                httpGet(url)
            } catch (e: Exception) {
                return@translateParagraphs Result.failure(IllegalStateException(netErr(e)))
            }
            if (code !in 200..299) return@translateParagraphs Result.failure(IllegalStateException("HTTP $code"))
            try {
                Result.success(parseGoogle(body))
            } catch (e: Exception) {
                Result.failure(IllegalStateException("解析失败"))
            }
        }
    }

    fun parseGoogle(body: String): String {
        val sb = StringBuilder()
        for (m in Regex("\\[\\s*\"((?:[^\"\\\\]|\\\\.)*)\"\\s*,\\s*\"").findAll(body)) {
            sb.append(unescapeJson(m.groupValues[1]))
        }
        val s = sb.toString().trim()
        if (s.isEmpty()) throw IllegalStateException("empty")
        return s
    }

    private fun escapeJson(s: String): String {
        val sb = StringBuilder(s.length + 16)
        for (ch in s) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) sb.append(String.format("\\u%04x", ch.code)) else sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescapeJson(s: String): String {
        if (!s.contains('\\')) return s
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\' || i + 1 >= s.length) {
                sb.append(c); i++; continue
            }
            val n = s[i + 1]
            when (n) {
                'n' -> { sb.append('\n'); i += 2 }
                'r' -> { sb.append('\r'); i += 2 }
                't' -> { sb.append('\t'); i += 2 }
                'b' -> { sb.append('\b'); i += 2 }
                'f' -> { sb.append('\u000c'); i += 2 }
                'u' -> {
                    if (i + 6 <= s.length) {
                        val hex = s.substring(i + 2, i + 6)
                        val code = hex.toIntOrNull(16)
                        if (code != null) { sb.append(code.toChar()); i += 6 } else { sb.append(n); i += 2 }
                    } else { sb.append(n); i += 2 }
                }
                else -> { sb.append(n); i += 2 }
            }
        }
        return sb.toString()
    }

    // ------------------------------------------------------------------ 工具

    /** 按段落切分，每段再按句子/长度切成不超过 maxLen 的块；保持顺序，结果按段落用空行拼回 */
    suspend fun translateParagraphs(text: String, maxLen: Int, block: suspend (String) -> Result<String>): Result<String> {
        val paragraphs = text.trim().split(Regex("\\n+")).map { it.trim() }.filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) return Result.failure(IllegalStateException("空内容"))
        val outParas = ArrayList<String>()
        for (p in paragraphs) {
            val pieces = chunkText(p, maxLen)
            val out = StringBuilder()
            for (piece in pieces) {
                val r = block(piece)
                r.fold(
                    onSuccess = { t ->
                        if (out.isNotEmpty()) out.append(" ")
                        out.append(t.trim())
                    },
                    onFailure = { return Result.failure(it) },
                )
            }
            outParas.add(out.toString())
        }
        return Result.success(outParas.joinToString("\n\n"))
    }

    /** 纯函数：把一段文字切成不超过 maxLen 的块（优先句子边界，其次空格，最后硬切） */
    fun chunkText(text: String, maxLen: Int): List<String> {
        val s = text.replace(Regex("[\\t ]+"), " ").trim()
        if (s.isEmpty()) return emptyList()
        if (s.length <= maxLen) return listOf(s)
        val parts = ArrayList<String>()
        val sentences = Regex("[^.!?。！？;；]+[.!?。！？;；]*\\s*").findAll(s).map { it.value }.toList()
            .ifEmpty { listOf(s) }
        var buf = StringBuilder()
        val flush = {
            if (buf.isNotBlank()) {
                parts.add(buf.toString().trim())
                buf = StringBuilder()
            }
        }
        for (sen in sentences) {
            if (sen.length > maxLen) {
                flush()
                var rest = sen.trim()
                while (rest.length > maxLen) {
                    var cut = rest.lastIndexOf(' ', maxLen)
                    if (cut < maxLen * 0.6) cut = maxLen
                    parts.add(rest.substring(0, cut).trim())
                    rest = rest.substring(cut).trim()
                }
                if (rest.isNotEmpty()) buf.append(rest).append(' ')
                continue
            }
            if (buf.isNotEmpty() && buf.length + sen.length > maxLen) flush()
            buf.append(sen)
        }
        flush()
        return parts.filter { it.isNotBlank() }
    }

    private fun netErr(e: Exception): String = when (e) {
        is java.net.SocketTimeoutException -> "超时"
        is java.net.UnknownHostException -> "无法解析域名"
        else -> e.message?.take(30) ?: e.javaClass.simpleName
    }

    private fun httpGet(url: String, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 10000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "application/json,text/plain,*/*")
            for ((k, v) in headers) setRequestProperty(k, v)
        }
        return read(c)
    }

    private fun httpPostJson(url: String, json: String, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json,*/*")
            for ((k, v) in headers) setRequestProperty(k, v)
        }
        val bytes = json.toByteArray(Charsets.UTF_8)
        c.setFixedLengthStreamingMode(bytes.size)
        c.outputStream.use { it.write(bytes) }
        return read(c)
    }

    private fun httpPostForm(url: String, form: String): Pair<Int, String> {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            setRequestProperty("Accept", "application/json,text/plain,*/*")
        }
        val bytes = form.toByteArray(Charsets.UTF_8)
        c.setFixedLengthStreamingMode(bytes.size)
        c.outputStream.use { it.write(bytes) }
        return read(c)
    }

    private fun read(c: HttpURLConnection): Pair<Int, String> {
        val code = c.responseCode
        val stream = if (code >= 400) c.errorStream else c.inputStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        c.disconnect()
        return code to body
    }
}