package com.wordpalace.app.core.reading

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedRepositoryTest {

    @Test
    fun `parse rss 2_0 items with html description and cdata`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel>
              <title>Test Feed</title>
              <item>
                <title><![CDATA[Hello <b>World</b>]]></title>
                <link>https://example.com/a</link>
                <description><![CDATA[<p>A <b>short</b> summary &amp; more</p>]]></description>
                <pubDate>Mon, 30 Dec 2026 08:00:00 GMT</pubDate>
              </item>
              <item>
                <title>Second</title>
                <link>https://example.com/b</link>
                <description>Plain text</description>
              </item>
            </channel></rss>
        """.trimIndent()
        val items = FeedRepository.parseFeed(xml)
        assertEquals(2, items.size)
        assertEquals("Hello World", items[0].title)
        assertEquals("https://example.com/a", items[0].link)
        assertEquals("A short summary & more", items[0].summary)
        assertEquals("2026-12-30", items[0].pubDate)
        assertEquals("Second", items[1].title)
        assertEquals("", items[1].pubDate)
    }

    @Test
    fun `parse atom entries with link href and updated date`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Atom Feed</title>
              <entry>
                <title>Atom Title</title>
                <link rel="alternate" href="https://example.org/post/1" />
                <summary>Atom summary text</summary>
                <updated>2026-12-29T10:00:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()
        val items = FeedRepository.parseFeed(xml)
        assertEquals(1, items.size)
        assertEquals("Atom Title", items[0].title)
        assertEquals("https://example.org/post/1", items[0].link)
        assertEquals("Atom summary text", items[0].summary)
        assertEquals("2026-12-29", items[0].pubDate)
    }

    @Test
    fun `invalid xml returns empty list`() {
        assertTrue(FeedRepository.parseFeed("<html><body>not a feed</body></html>").isEmpty())
        assertTrue(FeedRepository.parseFeed("").isEmpty())
    }

    @Test
    fun `strip html removes tags scripts entities and extra spaces`() {
        val raw = "<script>alert(1)</script><p>Hello&nbsp;&nbsp;<b>world</b></p><p>Line &amp; two</p>"
        val plain = FeedRepository.stripHtml(raw)
        assertEquals("Hello world\nLine & two", plain)
    }

    @Test
    fun `format date handles iso and rfc822`() {
        assertEquals("2026-12-30", FeedRepository.formatDate("Tue, 30 Dec 2026 09:00:00 +0800"))
        assertEquals("2026-12-30", FeedRepository.formatDate("2026-12-30T09:00:00+08:00"))
        assertEquals("not a date", FeedRepository.formatDate("not a date"))
    }
}