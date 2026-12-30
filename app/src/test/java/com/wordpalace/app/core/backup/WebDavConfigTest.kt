package com.wordpalace.app.core.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavConfigTest {
    @Test
    fun buildsFileUrlWithNormalization() {
        val c = WebDavConfig(baseUrl = "https://dav.example.com/dav/lexue/", username = "u", password = "p")
        assertEquals("https://dav.example.com/dav/lexue/lexue-backup.json", c.fileUrl)
        assertTrue(c.isConfigured)
    }

    @Test
    fun emptyBaseGivesEmptyUrl() {
        assertEquals("", WebDavConfig().fileUrl)
        assertFalse(WebDavConfig(baseUrl = "https://x", username = "u").isConfigured)
    }

    @Test
    fun customFileNameAndTrimLeadingSlash() {
        val c = WebDavConfig(baseUrl = "https://dav.example.com/dav", username = "u", password = "p", fileName = " /my.json ")
        assertEquals("https://dav.example.com/dav/my.json", c.fileUrl)
    }
}
