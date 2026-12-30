package com.wordpalace.app.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceDiversityTest {
    @Test
    fun taskLabelsCoverFourTypes() {
        assertEquals(4, SentenceTask.all.size)
        assertEquals(setOf("单词造句", "情景造句", "双词造句", "看中文写英文"), SentenceTask.all.map { SentenceTask.label(it) }.toSet())
        assertEquals("单词造句", SentenceTask.label("unknown"))
    }

    @Test
    fun promptsCarryContextAndRicherSchema() {
        val sc = AiGrading.scenarioPrompt("order", "在餐厅点餐", "I order a burger.")
        assertTrue(sc.contains("在餐厅点餐") && sc.contains("order") && sc.contains("I order a burger."))
        assertTrue(sc.contains("\"highlights\"") && sc.contains("\"alternatives\"") && sc.contains("\"grammar\""))
        val two = AiGrading.twoWordPrompt("improve", "habit", "I improve my reading habit.")
        assertTrue(two.contains("improve、habit") && two.contains("两个词是否都用对"))
        val mean = AiGrading.meaningPrompt("improve", "改善；提高", "I want to improve my English.")
        assertTrue(mean.contains("改善；提高") && mean.contains("看中文释义写英文句子"))
    }

    @Test
    fun parsesRicherFeedbackFields() {
        val raw = """```json
{"score": 86, "corrected": "I quickly finished my homework.", "comment": "用词准确，但别总用 very。", "highlights": ["时态正确", "目标词搭配自然"], "alternatives": ["I finished my homework in no time.", "He \"aced\" it."], "grammar": "finish doing sth；in no time 表示立刻", "tips": ["尝试更高级的时间状语"]}
```"""
        val fb = AiGrading.parseFeedback(raw)
        assertEquals(86, fb.score)
        assertEquals("I quickly finished my homework.", fb.corrected)
        assertEquals(listOf("时态正确", "目标词搭配自然"), fb.highlights)
        assertEquals(2, fb.alternatives.size)
        assertEquals("I finished my homework in no time.", fb.alternatives[0])
        assertEquals("He \"aced\" it.", fb.alternatives[1])
        assertEquals("finish doing sth；in no time 表示立刻", fb.grammar)
        assertEquals(listOf("尝试更高级的时间状语"), fb.tips)
    }

    @Test
    fun oldShortJsonStillParsesWithEmptyNewFields() {
        val fb = AiGrading.parseFeedback("""{"score": 70, "corrected": "x", "comment": "c", "tips": ["t"]}""")
        assertEquals(70, fb.score)
        assertTrue(fb.highlights.isEmpty())
        assertTrue(fb.alternatives.isEmpty())
        assertEquals("", fb.grammar)
    }
}
