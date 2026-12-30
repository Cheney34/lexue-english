package com.wordpalace.app.core.study

import com.wordpalace.app.core.content.ReciteSentence
import com.wordpalace.app.core.content.ReciteSentences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningQuizTest {
    @Test
    fun sentenceMeaningBuildsFourOptions() {
        val qs = ListeningQuiz.sentenceMeaning(ReciteSentences.all, count = 10, seed = 3L)
        assertEquals(10, qs.size)
        qs.forEach { q ->
            assertEquals(ListenMode.SENTENCE_MEANING, q.mode)
            assertEquals(4, q.options.size)
            assertTrue(q.options.contains(q.answer))
            assertTrue(q.explanation.contains(q.answer))
        }
        assertEquals(10, qs.map { it.audio }.toSet().size)
    }

    @Test
    fun sentenceClozeBlanksAWordAndKeepsFourOptions() {
        val qs = ListeningQuiz.sentenceCloze(ReciteSentences.all, extraWords = listOf("improve", "library", "weather", "journey"), count = 10, seed = 7L)
        assertEquals(10, qs.size)
        qs.forEach { q ->
            assertEquals(ListenMode.SENTENCE_CLOZE, q.mode)
            assertTrue(q.prompt.contains("______"))
            assertNotEquals(q.prompt, q.audio)
            assertEquals(4, q.options.size)
            assertTrue(q.options.any { it.equals(q.answer, ignoreCase = true) })
            assertTrue(q.audio.contains(q.answer))
        }
    }

    @Test
    fun candidateWordsSkipStopWords() {
        val cands = ListeningQuiz.candidateWords("The cat is on the mat and it is very happy.")
        assertTrue(cands.contains("cat"))
        assertTrue(cands.contains("happy"))
        assertTrue(cands.none { it.lowercase() == "the" || it.lowercase() == "very" || it.length < 3 })
    }

    @Test
    fun emptyInputsAreSafe() {
        assertTrue(ListeningQuiz.sentenceMeaning(emptyList()).isEmpty())
        assertTrue(ListeningQuiz.sentenceCloze(listOf(ReciteSentence("The a an.", "无", "t"))).isEmpty())
    }
}
