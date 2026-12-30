package com.wordpalace.app.core.mistake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MistakeLogicTest {
    @Test
    fun recordWrongAddsNewAndIncrementsExisting() {
        val a = MistakeLogic.recordWrong(emptyList(), "apple", "苹果", "/ˈæpl/", "拼写", now = 100L)
        assertEquals(1, a.size)
        assertEquals(1, a[0].wrongCount)
        assertEquals("拼写", a[0].lastSource)
        val b = MistakeLogic.recordWrong(a, "Apple", "", "", "听力", now = 200L)
        assertEquals(1, b.size)
        assertEquals(2, b[0].wrongCount)
        assertEquals("苹果", b[0].trans)
        assertEquals("/ˈæpl/", b[0].phonetic)
        assertEquals("听力", b[0].lastSource)
        assertEquals(200L, b[0].lastWrong)
        val c = MistakeLogic.recordWrong(b, "Apple", "苹果", "", "复习", now = 300L)
        assertEquals(3, c[0].wrongCount)
        assertEquals(0, c[0].correctStreak)
    }

    @Test
    fun recordCorrectRemovesAfterTwoInARow() {
        var list = MistakeLogic.recordWrong(emptyList(), "apple", "苹果", "", "拼写")
        list = MistakeLogic.recordCorrect(list, "apple")
        assertEquals(1, list.size)
        assertEquals(1, list[0].correctStreak)
        list = MistakeLogic.recordCorrect(list, "apple")
        assertTrue(list.isEmpty())
    }

    @Test
    fun wrongResetsCorrectStreakAndCorrectOnAbsentIsNoop() {
        var list = MistakeLogic.recordWrong(emptyList(), "apple", "苹果", "", "拼写")
        list = MistakeLogic.recordCorrect(list, "apple")
        list = MistakeLogic.recordWrong(list, "apple", "", "", "复习")
        assertEquals(0, list[0].correctStreak)
        assertEquals(2, list[0].wrongCount)
        val same = MistakeLogic.recordCorrect(list, "banana")
        assertEquals(list, same)
    }

    @Test
    fun removeAndSortByRecent() {
        var list = MistakeLogic.recordWrong(emptyList(), "a", "甲", "", "x", now = 10L)
        list = MistakeLogic.recordWrong(list, "b", "乙", "", "x", now = 30L)
        list = MistakeLogic.recordWrong(list, "c", "丙", "", "x", now = 20L)
        assertEquals(listOf("b", "c", "a"), MistakeLogic.sorted(list).map { it.word })
        assertEquals(listOf("b", "c"), MistakeLogic.remove(list, "A").map { it.word })
        assertTrue(MistakeLogic.recordWrong(list, "  ", now = 1L).size == 3)
    }
}
