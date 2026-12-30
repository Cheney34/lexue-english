package com.wordpalace.app.core.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeTranslateTest {
    @Test
    fun parsesMicrosoftResponse() {
        val body = """[{"translations":[{"text":"你好，世界","to":"zh-Hans"}],"detectedLanguage":{"language":"en","score":1.0}}]"""
        assertEquals("你好，世界", FreeTranslate.parseMicrosoft(body))
    }

    @Test
    fun parsesYoudaoResponse() {
        val body = """{"type":"EN2ZH_CN","errorCode":0,"translateResult":[[{"src":"hello","tgt":"你好"}],[{"src":"world","tgt":"世界"}]]}"""
        assertEquals("你好 世界", FreeTranslate.parseYoudao(body))
    }

    @Test
    fun parsesMyMemoryAndRejectsQuotaEcho() {
        val ok = """{"responseData":{"translatedText":"机器学习很有趣"},"responseStatus":200}"""
        assertEquals("机器学习很有趣", FreeTranslate.parseMyMemory(ok, "Machine learning is fun"))
        val quota = """{"quotaFinished":true,"responseData":{"translatedText":"MYMEMORY WARNING: YOU USED ALL..."},"responseStatus":200}"""
        assertThrows(Exception::class.java) { FreeTranslate.parseMyMemory(quota, "hello") }
        val echo = """{"responseData":{"translatedText":"hello"},"responseStatus":200}"""
        assertThrows(Exception::class.java) { FreeTranslate.parseMyMemory(echo, "hello") }
    }

    @Test
    fun parsesGoogleResponse() {
        val body = """[[["你好","hello",null,null,10],["世界","world",null,null,10]],null,"en"]"""
        assertEquals("你好世界", FreeTranslate.parseGoogle(body))
    }

    @Test
    fun chunksLongTextWithinLimitAndPreservesAllWords() {
        val text = "First sentence here. Second sentence follows closely! Third one? " +
            "Fourth sentence is quite a bit longer and has many words in it to push over the limit. Fifth."
        val chunks = FreeTranslate.chunkText(text, 50)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.all { it.length <= 50 })
        val joined = chunks.joinToString(" ").replace(Regex("\\s+"), " ")
        val original = text.replace(Regex("\\s+"), " ").trim()
        assertEquals(original, joined)
    }

    @Test
    fun chunkTextShortAndEmpty() {
        assertEquals(listOf("short text"), FreeTranslate.chunkText("  short   text ", 100))
        assertTrue(FreeTranslate.chunkText("   ", 10).isEmpty())
    }
}
