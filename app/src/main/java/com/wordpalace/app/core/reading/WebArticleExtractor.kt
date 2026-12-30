package com.wordpalace.app.core.reading

import java.nio.charset.Charset

data class ExtractedArticle(
    val title: String,
    val paragraphs: List<String>,
    val text: String,
)

/**
 * 应用内阅读：把网页 HTML 提取成干净的标题 + 段落（纯 JVM，可单测）。
 * 策略：去掉 script/style/nav/header/footer/aside；优先取 <article> 区域，取不到就整页找 <p>；
 * 段落太短（< 12 字符）丢弃，最多保留 120 段；没有 <p> 时退回纯文本按行拆分。
 */
object WebArticleExtractor {
    private val TITLE = Regex("(?is)<title[^>]*>(.*?)</title>")
    private val H1 = Regex("(?is)<h1[^>]*>(.*?)</h1>")
    private val DROP_BLOCKS = Regex(
        "(?is)<(script|style|noscript|svg|template|nav|header|footer|aside|form|iframe)[^>]*>.*?</\\1>"
    )
    private val ARTICLE = Regex("(?is)<article[^>]*>(.*?)</article>")
    private val PARAGRAPH = Regex("(?is)<p[^>]*>(.*?)</p>")
    private val CHARSET_IN_CONTENT_TYPE = Regex("(?i)charset=([\\w-]+)")
    private val META_CHARSET = Regex("(?i)<meta[^>]+charset=[\"']?([\\w-]+)")
    private val META_TAG_CHARSET = Regex("(?i)<meta[^>]+content=[\"'][^\"']*charset=([\\w-]+)")

    /** 从响应头 + 页面 meta 猜字符集（GBK 网页也能正确解码） */
    fun detectCharset(contentType: String?, headBytes: ByteArray): Charset {
        val candidates = ArrayList<String>()
        if (contentType != null) CHARSET_IN_CONTENT_TYPE.find(contentType)?.groupValues?.getOrNull(1)?.let { candidates.add(it) }
        val head = String(headBytes, Charsets.ISO_8859_1)
        META_CHARSET.find(head)?.groupValues?.getOrNull(1)?.let { candidates.add(it) }
        META_TAG_CHARSET.find(head)?.groupValues?.getOrNull(1)?.let { candidates.add(it) }
        for (name in candidates) {
            try {
                return Charset.forName(name)
            } catch (_: Exception) {
            }
        }
        return Charsets.UTF_8
    }

    fun extract(html: String): ExtractedArticle {
        if (html.isBlank()) return ExtractedArticle("", emptyList(), "")
        val title = (TITLE.find(html)?.groupValues?.getOrNull(1)?.let { FeedRepository.stripHtml(it) }
            ?: H1.find(html)?.groupValues?.getOrNull(1)?.let { FeedRepository.stripHtml(it) }
            ?: "").take(90)

        val cleaned = DROP_BLOCKS.replace(html, " ")
        val articleBlock = ARTICLE.findAll(cleaned).maxByOrNull { it.value.length }?.groupValues?.getOrNull(1)
        val region = if (articleBlock != null && FeedRepository.stripHtml(articleBlock).length >= 200) articleBlock else cleaned

        var paragraphs = PARAGRAPH.findAll(region)
            .map { FeedRepository.stripHtml(it.groupValues[1]).replace(Regex("\\s+"), " ").trim() }
            .filter { it.length >= 12 }
            .toList()

        if (paragraphs.isEmpty()) {
            val body = if (region.contains("<body", ignoreCase = true)) region.substringAfter(">", region) else region
            paragraphs = FeedRepository.stripHtml(body)
                .lines()
                .map { it.trim() }
                .filter { it.length >= 20 }
                .toList()
        }
        val finalParas = paragraphs.take(120)
        return ExtractedArticle(title = title, paragraphs = finalParas, text = finalParas.joinToString("\n\n"))
    }
}