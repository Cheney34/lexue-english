package com.wordpalace.app.core.reading

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

data class Feed(
    val id: String,
    val name: String,
    val url: String,
    val level: Int = 2,
    val cn: Boolean = false,
    val desc: String = "",
)

data class FeedCategory(
    val id: String,
    val name: String,
    val desc: String,
    val feeds: List<Feed>,
)

data class RssItem(
    val title: String,
    val link: String,
    val summary: String,
    val pubDate: String,
)

/**
 * RSS 订阅（2.4 原生）：
 * - 订阅源目录来自 assets/data/feeds.json（与旧版一致）
 * - 直接 HTTP GET 拉取 RSS 2.0 / Atom XML，用 JDK/Android 自带的 DOM 解析（不引入第三方库）
 * - 只展示标题 / 链接 / 摘要（摘要去 HTML 标签）；原文用浏览器打开；结果缓存于内存
 */
object FeedRepository {
    private val cache = ConcurrentHashMap<String, List<RssItem>>()

    fun cached(url: String): List<RssItem>? = cache[url]

    fun loadCategories(context: Context): List<FeedCategory> {
        return try {
            val text = context.assets.open("data/feeds.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val cats = JSONObject(text).optJSONArray("categories") ?: return emptyList()
            val out = ArrayList<FeedCategory>(cats.length())
            for (i in 0 until cats.length()) {
                val c = cats.optJSONObject(i) ?: continue
                val feeds = ArrayList<Feed>()
                c.optJSONArray("feeds")?.let { fa ->
                    for (j in 0 until fa.length()) {
                        val f = fa.optJSONObject(j) ?: continue
                        feeds.add(
                            Feed(
                                id = f.optString("id"),
                                name = f.optString("name"),
                                url = f.optString("url"),
                                level = f.optInt("level", 2),
                                cn = f.optBoolean("cn", false),
                                desc = f.optString("desc"),
                            )
                        )
                    }
                }
                out.add(FeedCategory(c.optString("id"), c.optString("name"), c.optString("desc"), feeds))
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchFeed(url: String): Result<List<RssItem>> = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Lexue/2.4")
                setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
            }
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                return@withContext Result.failure(IllegalStateException(friendly(e)))
            }
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("订阅源返回 HTTP $code"))
            }
            val bytes = conn.inputStream.use { readLimited(it) }
            val xml = String(bytes, Charsets.UTF_8)
            val items = parseFeed(xml).take(50)
            if (items.isEmpty()) {
                Result.failure(IllegalStateException("没有解析到文章（该地址可能不是 RSS/Atom）"))
            } else {
                cache[url] = items
                Result.success(items)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(friendly(e)))
        }
    }

    /** 2.5：应用内阅读——拉取原文网页并提取标题 + 段落（失败时调用方提供浏览器打开兜底） */
    suspend fun fetchArticle(url: String): Result<ExtractedArticle> = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Mobile Safari/537.36"
                )
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            }
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                return@withContext Result.failure(IllegalStateException(friendly(e)))
            }
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("原文页面返回 HTTP $code"))
            }
            val bytes = conn.inputStream.use { readLimited(it, 3_000_000) }
            val head = bytes.copyOfRange(0, minOf(2048, bytes.size))
            val charset = WebArticleExtractor.detectCharset(conn.contentType, head)
            val html = String(bytes, charset)
            val article = WebArticleExtractor.extract(html)
            if (article.paragraphs.isEmpty()) {
                Result.failure(IllegalStateException("没能从原页面提取出正文（可能是动态渲染或付费墙页面）"))
            } else {
                Result.success(article)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(friendly(e)))
        }
    }

    private fun friendly(e: Exception): String = when (e) {
        is SocketTimeoutException -> "连接超时，稍后重试"
        is UnknownHostException -> "无法解析域名（可能被网络屏蔽）"
        else -> "加载失败：${e.message?.take(60) ?: e.javaClass.simpleName}"
    }

    private fun readLimited(input: InputStream, maxBytes: Int = 2_500_000): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** 解析 RSS 2.0（<item>）或 Atom（<entry>）XML，返回条目列表（纯 JVM 可测） */
    fun parseFeed(xml: String): List<RssItem> {
        val cleaned = xml.trim().trimStart('\uFEFF')
        if (cleaned.isEmpty()) return emptyList()
        return try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = false
            try {
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            } catch (_: Exception) {
            }
            val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(cleaned)))
            val root = doc.documentElement ?: return emptyList()
            val items = ArrayList<RssItem>()
            collectElements(root, "item", items)
            if (items.isEmpty()) collectElements(root, "entry", items)
            items.filter { it.title.isNotBlank() && it.link.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun collectElements(root: Element, tag: String, out: MutableList<RssItem>) {
        val nodes = root.getElementsByTagName(tag)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val title = childText(el, "title")
            val link = if (tag == "entry") atomLink(el) else childText(el, "link")
            val rawSummary = firstNonEmpty(
                childText(el, "description"),
                childText(el, "summary"),
                childText(el, "content"),
                childText(el, "content:encoded"),
            )
            val date = firstNonEmpty(
                childText(el, "pubDate"),
                childText(el, "published"),
                childText(el, "updated"),
                childText(el, "dc:date"),
            )
            out.add(
                RssItem(
                    title = stripHtml(title),
                    link = link.trim(),
                    summary = stripHtml(rawSummary).take(600),
                    pubDate = formatDate(date),
                )
            )
        }
    }

    private fun atomLink(entry: Element): String {
        val links = entry.getElementsByTagName("link")
        var fallback = ""
        for (i in 0 until links.length) {
            val el = links.item(i) as? Element ?: continue
            val href = el.getAttribute("href").trim()
            if (href.isEmpty()) continue
            val rel = el.getAttribute("rel").trim()
            if (rel == "alternate" || rel.isEmpty()) return href
            if (fallback.isEmpty()) fallback = href
        }
        return fallback.ifEmpty { childText(entry, "id") }
    }

    private fun childText(parent: Element, tag: String): String {
        val list = parent.getElementsByTagName(tag)
        for (i in 0 until list.length) {
            val node = list.item(i) ?: continue
            // 只取当前元素的直接子节点？RSS 的 description 里可能嵌 HTML；直接子级为准
            if (node.parentNode === parent) return node.textContent?.trim().orEmpty()
        }
        // 有些源把 link 嵌在深层；退而取第一个
        val first = list.item(0) as? Node
        return first?.textContent?.trim().orEmpty()
    }

    private fun firstNonEmpty(vararg values: String): String = values.firstOrNull { it.isNotBlank() }.orEmpty()

    /** 去掉 HTML 标签与常见实体，压缩空白 */
    fun stripHtml(input: String): String {
        if (input.isBlank()) return ""
        val noBlock = input
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
        val decoded = noBlock
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace(Regex("&#(\\d+);")) { m ->
                m.groupValues[1].toIntOrNull()?.let { code -> String(Character.toChars(code)) } ?: ""
            }
            .replace(Regex("&#x([0-9a-fA-F]+);")) { m ->
                m.groupValues[1].toIntOrNull(16)?.let { code -> String(Character.toChars(code)) } ?: ""
            }
        return decoded
            .lines()
            .map { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .trim()
    }

    /** 常见 RFC822 / ISO8601 日期字符串 → yyyy-MM-dd（解析失败原样返回，限长 30） */
    fun formatDate(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return ""
        val iso = Regex("(\\d{4})-(\\d{2})-(\\d{2})").find(t)
        if (iso != null) return "${iso.groupValues[1]}-${iso.groupValues[2]}-${iso.groupValues[3]}"
        // RFC822: "Mon, 30 Dec 2026 12:00:00 GMT"
        val rfc = Regex("(\\d{1,2})\\s+([A-Za-z]{3})\\s+(\\d{4})").find(t)
        if (rfc != null) {
            val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val mi = months.indexOfFirst { it.equals(rfc.groupValues[2], ignoreCase = true) }
            if (mi >= 0) {
                return "${rfc.groupValues[3]}-${String.format("%02d", mi + 1)}-${rfc.groupValues[1].padStart(2, '0')}"
            }
        }
        return t.take(30)
    }
}