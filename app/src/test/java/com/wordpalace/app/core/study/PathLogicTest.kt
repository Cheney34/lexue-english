package com.wordpalace.app.core.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PathLogicTest {
    @Test
    fun splitsWordsIntoLessonsAndUnits() {
        val words = (1..45).map { "word$it" }
        val lessons = PathLogic.lessons(words)
        assertEquals(6, lessons.size)
        assertEquals(0, lessons[0].index)
        assertEquals(1, lessons[0].unit)
        assertEquals(8, lessons[0].words.size)
        assertEquals(PathLesson(0, 1, (1..8).map { "word$it" }), lessons[0])
        assertEquals(5, lessons[5].index)
        assertEquals(2, lessons[5].unit)
        assertEquals(5, lessons[5].words.size)
    }

    @Test
    fun capsAtMaxLessonsAndDeduplicates() {
        val words = (1..500).map { "w$it" } + listOf("w1", " w2 ", "")
        val lessons = PathLogic.lessons(words)
        assertEquals(PathLogic.MAX_LESSONS, lessons.size)
        assertTrue(lessons.all { it.words.size == PathLogic.LESSON_SIZE })
    }

    @Test
    fun bossLessonIsEveryUnitLastLesson() {
        assertTrue(PathLogic.isBoss(4))
        assertTrue(PathLogic.isBoss(9))
        assertFalse(PathLogic.isBoss(0))
        assertFalse(PathLogic.isBoss(5))
        assertFalse(PathLogic.isBoss(-1))
    }

    @Test
    fun unlockRules() {
        assertTrue(PathLogic.isUnlocked(0, emptySet()))
        assertFalse(PathLogic.isUnlocked(1, emptySet()))
        assertTrue(PathLogic.isUnlocked(1, setOf(0)))
        assertTrue(PathLogic.isUnlocked(0, setOf(0)))
        assertTrue(PathLogic.isUnlocked(3, setOf(3)))
        assertFalse(PathLogic.isUnlocked(3, setOf(1)))
        assertTrue(PathLogic.isUnlocked(3, setOf(2)))
    }

    @Test
    fun currentLessonAndProgress() {
        val d = setOf(0, 1, 2)
        assertEquals(3, PathLogic.current(d, 10))
        assertEquals(-1, PathLogic.current((0 until 5).toSet(), 5))
        assertEquals(30, PathLogic.progressPercent(d, 10))
        assertEquals(0, PathLogic.progressPercent(emptySet(), 0))
        assertEquals(100, PathLogic.progressPercent((0 until 3).toSet(), 3))
        assertEquals(4, PathLogic.doneCount(d + 9, 10))
    }

    @Test
    fun emptyWordsGivesNoLessons() {
        assertTrue(PathLogic.lessons(emptyList()).isEmpty())
        assertEquals(0, PathLogic.unitCount(emptyList()))
    }
}
