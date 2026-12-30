package com.wordpalace.app.core.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonQuizTest {
    private fun entry(i: Int, w: String, t: String) = WordEntry(i, w, "/$w/", t, "", i)

    private val lesson = (1..8).map { entry(it, "word$it", "释义$it") }
    private val pool = (11..30).map { entry(it, "extra$it", "额外释义$it") }

    @Test
    fun buildsOneQuestionPerWordWithFourOptions() {
        val qs = LessonQuiz.build(lesson, pool, seed = 7L)
        assertEquals(8, qs.size)
        qs.forEach { q ->
            assertEquals(4, q.options.size)
            assertTrue(q.options.contains(q.answer))
            assertEquals(q.options.count { it == q.answer }, 1)
        }
        assertEquals(QuizKind.ZH, qs[0].kind)
        assertEquals("释义1", qs[0].answer)
        assertEquals(QuizKind.EN, qs[1].kind)
        assertEquals("word2", qs[1].answer)
        assertTrue(qs[1].trans.contains("释义2"))
    }

    @Test
    fun deterministicWithSameSeedAndDiffersWithOtherSeed() {
        val a = LessonQuiz.build(lesson, pool, seed = 1L)
        val b = LessonQuiz.build(lesson, pool, seed = 1L)
        assertEquals(a, b)
        val c = LessonQuiz.build(lesson, pool, seed = 99L)
        assertNotEquals(a.map { it.options }.first(), c.map { it.options }.first())
    }

    @Test
    fun emptyLessonGivesEmptyQuiz() {
        assertTrue(LessonQuiz.build(emptyList(), pool).isEmpty())
    }
}
