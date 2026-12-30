package com.wordpalace.app.core.study

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** 金样例：与旧版 store.js applyReview / streak / recentDaily / cardStats 逐项对齐 */
class Sm2Test {

    private val now = 1_000_000_000_000L
    private fun card(
        state: String = STATE_NEW,
        ease: Double = 2.5,
        interval: Int = 0,
        reps: Int = 0,
        lapses: Int = 0,
    ) = Card(id = "w", word = "w", ease = ease, interval = interval, reps = reps, lapses = lapses, state = state, createdAt = now)

    @Test
    fun `forgot resets reps and schedules 10 minutes later`() {
        val out = Sm2.applyReview(card(), 0, now)
        assertEquals(0, out.reps)
        assertEquals(0, out.interval)
        assertEquals(1, out.lapses)
        assertEquals(STATE_LEARNING, out.state)
        assertEquals(now + 600_000L, out.due)
        assertEquals(now, out.lastReview)
        assertEquals(2.18, out.ease, 1e-9)
    }

    @Test
    fun `fuzzy passes with one day interval and lowers ease`() {
        val out = Sm2.applyReview(card(), 1, now)
        assertEquals(1, out.reps)
        assertEquals(1, out.interval)
        assertEquals(0, out.lapses)
        assertEquals(STATE_REVIEW, out.state)
        assertEquals(now + 86_400_000L, out.due)
        assertEquals(2.36, out.ease, 1e-9)
    }

    @Test
    fun `good and easy on a new card both give one day`() {
        val good = Sm2.applyReview(card(), 2, now)
        assertEquals(1, good.interval)
        assertEquals(1, good.reps)
        assertEquals(STATE_REVIEW, good.state)
        assertEquals(2.5, good.ease, 1e-9)

        val easy = Sm2.applyReview(card(), 3, now)
        assertEquals(1, easy.interval)
        assertEquals(2.6, easy.ease, 1e-9)
    }

    @Test
    fun `second rep jumps to six days without using ease`() {
        val out = Sm2.applyReview(card(state = STATE_REVIEW, ease = 2.36, interval = 1, reps = 1), 2, now)
        assertEquals(2, out.reps)
        assertEquals(6, out.interval)
        assertEquals(now + 6 * 86_400_000L, out.due)
        assertEquals(2.36, out.ease, 1e-9)
    }

    @Test
    fun `third rep multiplies interval by ease with half up rounding`() {
        val out = Sm2.applyReview(card(state = STATE_REVIEW, ease = 2.5, interval = 6, reps = 2), 2, now)
        assertEquals(3, out.reps)
        assertEquals(15, out.interval)
        assertEquals(now + 15 * 86_400_000L, out.due)
    }

    @Test
    fun `easy multiplies again by 1_3 and rounds half up`() {
        val out = Sm2.applyReview(card(state = STATE_REVIEW, ease = 2.5, interval = 15, reps = 3), 3, now)
        assertEquals(4, out.reps)
        assertEquals(49, out.interval)
        assertEquals(now + 49 * 86_400_000L, out.due)
        assertEquals(2.6, out.ease, 1e-9)
    }

    @Test
    fun `ease never drops below 1_3`() {
        val out = Sm2.applyReview(card(state = STATE_REVIEW, ease = 1.3, interval = 10, reps = 5), 0, now)
        assertEquals(1.3, out.ease, 1e-9)
        assertEquals(0, out.interval)
        assertEquals(0, out.reps)
    }

    @Test
    fun `learning card marked good becomes review`() {
        val out = Sm2.applyReview(card(state = STATE_LEARNING, ease = 2.18, interval = 0, reps = 0, lapses = 1), 2, now)
        assertEquals(1, out.reps)
        assertEquals(1, out.interval)
        assertEquals(1, out.lapses)
        assertEquals(STATE_REVIEW, out.state)
    }

    @Test
    fun `streak counts back from yesterday when today has no review`() {
        val today = LocalDate.of(2026, 12, 30)
        val daily = mapOf(
            "2026-12-30" to DailyRow("2026-12-30", 0, 0, 0),
            "2026-12-29" to DailyRow("2026-12-29", 3, 1, 0),
            "2026-12-28" to DailyRow("2026-12-28", 2, 0, 0),
            "2026-12-27" to DailyRow("2026-12-27", 1, 0, 0),
        )
        assertEquals(3, DailyLogic.streak(daily, today))
        assertEquals(0, DailyLogic.streak(emptyMap(), today))

        val withToday = daily + ("2026-12-30" to DailyRow("2026-12-30", 2, 0, 0))
        assertEquals(4, DailyLogic.streak(withToday, today))
    }

    @Test
    fun `recent daily returns seven zero filled ascending points`() {
        val today = LocalDate.of(2026, 12, 30)
        val daily = mapOf(
            "2026-12-30" to DailyRow("2026-12-30", 5, 2, 0),
            "2026-12-24" to DailyRow("2026-12-24", 1, 0, 0),
        )
        val pts = DailyLogic.recentDaily(daily, today)
        assertEquals(7, pts.size)
        assertEquals("12/24", pts.first().label)
        assertEquals(1, pts.first().reviewed)
        assertEquals("12/30", pts.last().label)
        assertEquals(5, pts.last().reviewed)
        assertEquals(2, pts.last().learned)
        assertEquals(0, pts[1].reviewed)
    }

    @Test
    fun `card stats follows legacy buckets`() {
        val cards = listOf(
            Card(id = "a", word = "a", state = STATE_NEW, interval = 0, due = now + 1),
            Card(id = "b", word = "b", state = STATE_LEARNING, interval = 0, due = now - 1),
            Card(id = "c", word = "c", state = STATE_REVIEW, interval = 21, due = now - 5),
            Card(id = "d", word = "d", state = STATE_REVIEW, interval = 10, due = now - 5),
        )
        val s = cardStats(cards, now)
        assertEquals(4, s.total)
        assertEquals(1, s.newCount)
        assertEquals(1, s.learning)
        assertEquals(2, s.review)
        assertEquals(1, s.mastered)
        assertEquals(3, s.due)
    }
}
