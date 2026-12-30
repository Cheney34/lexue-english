package com.wordpalace.app.core.study

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max

/**
 * SM-2 变体：与旧版 store.js applyReview 逐项一致（含 ease 公式与简单档 ×1.3）。
 * grade: 0=忘记 1=模糊 2=记得 3=简单 → q = 2/3/4/5
 */
object Sm2 {
    private val Q = intArrayOf(2, 3, 4, 5)

    fun applyReview(card: Card, grade: Int, now: Long = System.currentTimeMillis()): Card {
        val q = if (grade in Q.indices) Q[grade] else 4
        var interval = card.interval
        var reps = card.reps
        var lapses = card.lapses
        var state = card.state
        val due: Long
        if (q < 3) {
            lapses += 1
            reps = 0
            interval = 0
            state = STATE_LEARNING
            due = now + 10 * 60 * 1000L          // 10 分钟后重来
        } else {
            reps += 1
            if (state == STATE_NEW || state == STATE_LEARNING) state = STATE_REVIEW
            interval = when {
                reps == 1 -> 1
                reps == 2 -> 6
                else -> max(1, Math.round(interval * card.ease).toInt())
            }
            if (grade == 3) interval = max(1, Math.round(interval * 1.3).toInt())
            due = now + interval * 86400000L
        }
        val ease = max(1.3, card.ease + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)))
        return card.copy(
            interval = interval,
            reps = reps,
            lapses = lapses,
            state = state,
            due = due,
            lastReview = now,
            ease = ease,
        )
    }
}

/** 打卡 / 日期统计：与旧版 store.js streak / recentDaily 同口径（设备本地时区日期） */
object DailyLogic {
    private val FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun dayKey(date: LocalDate = LocalDate.now()): String = date.format(FMT)

    /** 连续打卡：今天没复习不清零，从昨天开始往回数 */
    fun streak(daily: Map<String, DailyRow>, today: LocalDate = LocalDate.now()): Int {
        val set = daily.filterValues { it.reviewed > 0 }.keys
        var n = 0
        var d = today
        if (dayKey(d) !in set) d = d.minusDays(1)
        while (dayKey(d) in set) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** 近 days 天（含今天，缺的补 0），按时间升序 */
    fun recentDaily(daily: Map<String, DailyRow>, today: LocalDate = LocalDate.now(), days: Int = 7): List<DailyPoint> {
        val out = ArrayList<DailyPoint>(days)
        for (i in days - 1 downTo 0) {
            val d = today.minusDays(i.toLong())
            val key = dayKey(d)
            val row = daily[key]
            out.add(
                DailyPoint(
                    d = key,
                    label = "${d.monthValue}/${d.dayOfMonth}",
                    reviewed = row?.reviewed ?: 0,
                    learned = row?.learned ?: 0,
                )
            )
        }
        return out
    }
}

/** 词卡统计：与旧版 store.js cardStats 同口径 */
fun cardStats(cards: List<Card>, now: Long = System.currentTimeMillis()): CardStats {
    var total = 0
    var newCount = 0
    var learning = 0
    var review = 0
    var mastered = 0
    var due = 0
    for (c in cards) {
        total++
        when (c.state) {
            STATE_NEW -> newCount++
            STATE_LEARNING -> learning++
            else -> review++
        }
        if (c.interval >= 21) mastered++
        if (c.due <= now) due++
    }
    return CardStats(total, newCount, learning, review, mastered, due)
}
