package com.wordpalace.app.core.mistake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MistakePracticeTest {
    private fun entries() = listOf(
        MistakeEntry("apple", "苹果", "", 3, 0, 3L, "拼写"),
        MistakeEntry("banana", "香蕉", "", 1, 0, 2L, "复习"),
        MistakeEntry("cherry", "樱桃", "", 2, 1, 1L, "听力"),
        MistakeEntry("peach", "桃子", "", 1, 0, 4L, "拼写"),
    )

    @Test
    fun summaryAggregates() {
        val s = MistakeSummaryLogic.summarize(entries())
        assertEquals(4, s.total)
        assertEquals(7, s.totalWrong)
        assertEquals(3, s.pending)
        assertEquals(listOf("拼写" to 2, "复习" to 1, "听力" to 1), s.bySource)
        assertEquals(listOf("apple", "cherry", "banana"), s.top.map { it.word })
        val empty = MistakeSummaryLogic.summarize(emptyList())
        assertEquals(0, empty.total)
        assertTrue(empty.bySource.isEmpty())
    }

    @Test
    fun quizRotatesThreeKindsAndOptions() {
        val extra = listOf("葡萄", "西瓜", "梨", "苹果", "香蕉")
        val qs = MistakeQuiz.build(entries(), extra, seed = 5L)
        assertEquals(4, qs.size)
        assertEquals(listOf(MistakeQuizKind.CHOICE, MistakeQuizKind.LISTEN, MistakeQuizKind.SPELL, MistakeQuizKind.CHOICE), qs.map { it.kind })
        val choice = qs[0]
        assertEquals(4, choice.options.size)
        assertTrue(choice.options.contains(choice.answer))
        assertEquals(choice.options.distinct().size, choice.options.size)
        assertTrue(qs[2].options.isEmpty())
        assertEquals("cherry", qs[2].answer)
        assertEquals(qs, MistakeQuiz.build(entries(), extra, seed = 5L))
    }

    @Test
    fun blankTransEntriesSkipped() {
        val qs = MistakeQuiz.build(listOf(MistakeEntry("x", "", "", 1, 0, 1L, "拼写")), emptyList())
        assertTrue(qs.isEmpty())
    }
}
