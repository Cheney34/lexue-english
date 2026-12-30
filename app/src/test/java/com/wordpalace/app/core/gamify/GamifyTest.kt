package com.wordpalace.app.core.gamify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamifyTest {

    @Test
    fun `xp table matches grade mapping`() {
        assertEquals(listOf(1, 6, 10, 12), (0..3).map { GamifyLogic.xpForGrade(it) })
    }

    @Test
    fun `levels follow quadratic thresholds`() {
        assertEquals(1, GamifyLogic.levelFor(0))
        assertEquals(1, GamifyLogic.levelFor(49))
        assertEquals(2, GamifyLogic.levelFor(50))
        assertEquals(2, GamifyLogic.levelFor(199))
        assertEquals(3, GamifyLogic.levelFor(200))
        assertEquals(3, GamifyLogic.levelFor(449))
        assertEquals(4, GamifyLogic.levelFor(450))
    }

    @Test
    fun `progress within level is linear`() {
        assertEquals(0f, GamifyLogic.levelProgress(50), 0.0001f)
        assertEquals(0.5f, GamifyLogic.levelProgress(125), 0.0001f)
        assertEquals(0.5f, GamifyLogic.levelProgress(325), 0.0001f)
    }

    @Test
    fun `xp in level pair reports gained and required`() {
        assertEquals(75 to 150, GamifyLogic.xpInLevel(125))
        assertEquals(0 to 50, GamifyLogic.xpInLevel(0))
    }

    @Test
    fun `adding xp updates total and day bucket and checks in`() {
        val s = GamifyLogic.addXp(GamifyState(), 10, "2026-12-30")
        assertEquals(10, s.totalXp)
        assertEquals(10, GamifyLogic.todayXp(s, "2026-12-30"))
        assertTrue(GamifyLogic.isCheckedIn(s, "2026-12-30"))
        assertFalse(GamifyLogic.isCheckedIn(s, "2026-12-29"))
        assertEquals(s, GamifyLogic.addXp(s, 0, "2026-12-30"))
    }

    @Test
    fun `goal progress clamps between zero and one`() {
        val s = GamifyState(goalXp = 50)
        assertEquals(0.4f, GamifyLogic.goalProgress(s.copy(xpByDay = mapOf("d" to 20)), "d"), 0.001f)
        assertEquals(1f, GamifyLogic.goalProgress(s.copy(xpByDay = mapOf("d" to 80)), "d"), 0.001f)
        assertEquals(0f, GamifyLogic.goalProgress(s.copy(xpByDay = emptyMap()), "d"), 0.001f)
    }

    @Test
    fun `prune keeps most recent days only`() {
        val map = (1..10).associate { "d$it" to 5 }
        val s = GamifyState(totalXp = 50, xpByDay = map)
        val pruned = GamifyLogic.prune(s, (1..10).reversed().map { "d$it" }, keepDays = 3)
        assertEquals(setOf("d10", "d9", "d8"), pruned.xpByDay.keys)
        assertEquals(50, pruned.totalXp)
    }
}