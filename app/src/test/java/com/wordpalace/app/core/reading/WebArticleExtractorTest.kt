package com.wordpalace.app.core.reading

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebArticleExtractorTest {
    @Test
    fun prefersArticleBlockAndDropsScripts() {
        val html = """
            <html><head><title>My &amp; Title</title></head><body>
            <nav>Home | About | Login</nav>
            <article><h1>Ignored heading</h1>
              <p>This is the first real paragraph of the article with enough words.</p>
              <script>var x = "<p>evil script paragraph that should never appear</p>";</script>
              <p>Second paragraph continues the story and also has plenty of words.</p>
            </article>
            <footer>Copyright 2026 nobody reads this footer text at all</footer>
            </body></html>
        """.trimIndent()
        val a = WebArticleExtractor.extract(html)
        assertEquals("My & Title", a.title)
        assertEquals(2, a.paragraphs.size)
        assertTrue(a.paragraphs[0].startsWith("This is the first real paragraph"))
        assertTrue(a.paragraphs[1].startsWith("Second paragraph"))
        assertFalse(a.text.contains("evil script"))
        assertFalse(a.text.contains("Copyright"))
    }

    @Test
    fun fallsBackToParagraphsAcrossBody() {
        val html = "<html><body><p>Short</p><p>A sufficiently long paragraph that should be kept by the extractor.</p>" +
            "<aside>sidebar junk with more than twelve chars</aside></body></html>"
        val a = WebArticleExtractor.extract(html)
        assertEquals(1, a.paragraphs.size)
        assertTrue(a.paragraphs[0].startsWith("A sufficiently long"))
    }

    @Test
    fun fallsBackToLineSplitWhenNoParagraphTags() {
        val html = "<html><body><div>First line of a plain text article that is long enough.</div>" +
            "<div>Second line of the plain text article also clearly long enough.</div></body></html>"
        val a = WebArticleExtractor.extract(html)
        assertTrue(a.paragraphs.size >= 1)
        assertTrue(a.text.contains("First line"))
    }

    @Test
    fun detectsCharsetFromHeaderMetaAndDefaultsUtf8() {
        assertEquals("GBK", WebArticleExtractor.detectCharset("text/html; charset=gbk", ByteArray(0)).name())
        val meta = "<html><head><meta charset=\"gb2312\"></head>".toByteArray(Charsets.ISO_8859_1)
        assertEquals("GB2312", WebArticleExtractor.detectCharset("text/html", meta).name())
        assertEquals("UTF-8", WebArticleExtractor.detectCharset(null, "<html>".toByteArray()).name())
    }

    @Test
    fun blankHtmlReturnsEmpty() {
        assertTrue(WebArticleExtractor.extract("").paragraphs.isEmpty())
    }
}
