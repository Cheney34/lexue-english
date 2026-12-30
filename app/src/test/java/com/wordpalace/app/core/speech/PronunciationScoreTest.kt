package com.wordpalace.app.core.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PronunciationScoreTest {

    @Test
    fun `exact match scores 100 with every letter ok`() {
        val r = PronunciationScore.evaluate("apple", "apple")
        assertEquals(100, r.score)
        assertTrue(r.letters.all { it.ok })
        assertEquals("apple", r.heard)
    }

    @Test
    fun `normalize strips case and punctuation`() {
        assertEquals("helloworld", PronunciationScore.normalize("Hello, World!"))
        assertEquals("dont", PronunciationScore.normalize("don't"))
        assertEquals("dont", PronunciationScore.normalize("don’t"))
    }

    @Test
    fun `similar recognized word gets partial score and marks mismatched letters`() {
        val r = PronunciationScore.evaluate("apple", "apples")
        assertEquals(83, r.score)
        assertTrue(r.letters.all { it.ok })
    }

    @Test
    fun `substitution marks the wrong letter`() {
        val r = PronunciationScore.evaluate("cat", "car")
        assertEquals(67, r.score)
        assertEquals(listOf(true, true, false), r.letters.map { it.ok })
        assertEquals('t', r.letters.last().ch)
    }

    @Test
    fun `empty recognition scores zero and empty target returns zero`() {
        val r = PronunciationScore.evaluate("apple", "")
        assertEquals(0, r.score)
        assertTrue(r.letters.none { it.ok })
        assertEquals(0, PronunciationScore.evaluate("", "apple").score)
    }

    @Test
    fun `verdict buckets follow score`() {
        assertEquals("发音很准！", PronunciationScore.evaluate("apple", "apple").verdict)
        assertFalse(PronunciationScore.evaluate("apple", "zzzzz").letters.any { it.ok })
    }
}