package com.wordpalace.app.feature.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryLogicTest {

    @Test
    fun `extract title from ai draft first line with prefix`() {
        val draft = "标题：Unit 3 词汇笔记\n\n- apple 苹果\n- banana 香蕉"
        assertEquals("Unit 3 词汇笔记", extractTitle(draft))
    }

    @Test
    fun `extract title strips markdown heading markers`() {
        val draft = "## 英语笔记\n\n- 内容"
        assertEquals("英语笔记", extractTitle(draft))
    }

    @Test
    fun `extract title falls back when draft is empty`() {
        assertEquals("AI 整理笔记", extractTitle("   \n  "))
    }

    @Test
    fun `extract title truncates long first line`() {
        val long = "a".repeat(60)
        assertEquals(30, extractTitle(long).length)
    }
}