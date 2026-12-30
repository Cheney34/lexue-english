package com.wordpalace.app.core.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReciteSentencesTest {
    @Test
    fun sentenceBankIsUsableAndUnique() {
        val all = ReciteSentences.all
        assertTrue(all.size >= 20)
        assertTrue(all.all { it.en.isNotBlank() && it.zh.isNotBlank() && it.tag.isNotBlank() })
        assertEquals(all.size, all.map { it.en }.toSet().size)
    }
}
