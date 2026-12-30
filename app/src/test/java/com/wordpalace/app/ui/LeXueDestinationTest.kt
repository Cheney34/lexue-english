package com.wordpalace.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LeXueDestinationTest {

    @Test
    fun `five top level destinations in 2_4 note order`() {
        assertEquals(
            listOf("home", "study", "reading", "library", "mine"),
            LeXueDestination.entries.map { it.route },
        )
        assertEquals(
            listOf("首页", "学习", "阅读", "文库", "我的"),
            LeXueDestination.entries.map { it.label },
        )
    }

    @Test
    fun `routes and labels are unique and non blank`() {
        val routes = LeXueDestination.entries.map { it.route }
        val labels = LeXueDestination.entries.map { it.label }
        assertEquals(routes.size, routes.toSet().size)
        assertEquals(labels.size, labels.toSet().size)
        assertTrue(routes.none { it.isBlank() })
        assertTrue(labels.none { it.isBlank() })
    }
}
