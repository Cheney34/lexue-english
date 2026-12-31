package com.wordpalace.app.core.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SentencePronunciationTest {
    private val sentence = "The earlier you start, the more you will learn."

    @Test
    fun perfectSentenceScoresFullMarks() {
        val r = PronunciationScore.evaluateSentence(sentence, "the earlier you start the more you will learn")
        assertEquals(100, r.score)
        assertTrue(r.words.isNotEmpty())
        assertTrue(r.words.all { it.ok })
        assertEquals("发音很准！", r.verdict)
    }

    @Test
    fun missingWordLowersScoreAndMarksThatWord() {
        val r = PronunciationScore.evaluateSentence(sentence, "the earlier you the more you will learn")
        assertTrue(r.score < 100)
        assertTrue(r.score >= 70)
        val missed = r.words.first { it.word.equals("start", ignoreCase = true) }
        assertTrue(!missed.ok)
        assertTrue(r.words.filter { !it.word.equals("start", ignoreCase = true) }.all { it.ok })
    }

    @Test
    fun extraWordPenalizesButKeepsTargetMatches() {
        val r = PronunciationScore.evaluateSentence("I like apples.", "I really like green apples today")
        assertTrue(r.score < 100)
        assertTrue(r.words.all { it.ok })
    }

    @Test
    fun emptyOrGarbageHeardScoresZero() {
        val empty = PronunciationScore.evaluateSentence(sentence, "")
        assertEquals(0, empty.score)
        assertTrue(empty.words.all { !it.ok })
        val garbage = PronunciationScore.evaluateSentence("I like apples.", "banana orange grape")
        assertTrue(garbage.score <= 40)
    }

    @Test
    fun tokenizeIgnoresPunctuation() {
        assertEquals(listOf("Don't", "stop", "learning"), PronunciationScore.tokenizeWords("Don't stop, learning!"))
        assertEquals(emptyList<String>(), PronunciationScore.tokenizeWords("..."))
    }
}
