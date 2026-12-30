package com.wordpalace.app.core.gamify

/**
 * 打卡积分（XP）：纯逻辑，便于单测。
 * - 每次答题按评分给 XP：忘记 1 / 模糊 6 / 记得 10 / 太简单 12
 * - 等级：升到 Lv.n 所需累计 XP = 50 × (n-1)²（Lv.1=0，Lv.2=50，Lv.3=200，Lv.4=450 …）
 * - 当天 XP > 0 即视为已打卡；每日目标默认 50 XP
 */
data class GamifyState(
    val totalXp: Int = 0,
    val xpByDay: Map<String, Int> = emptyMap(),
    val goalXp: Int = DEFAULT_GOAL_XP,
) {
    companion object {
        const val DEFAULT_GOAL_XP = 50
        const val MIN_GOAL_XP = 20
        const val MAX_GOAL_XP = 300
    }
}

object GamifyLogic {
    fun xpForGrade(grade: Int): Int = when (grade) {
        0 -> 1
        1 -> 6
        2 -> 10
        else -> 12
    }

    /** 达到 level 级所需累计 XP（level >= 1） */
    fun xpForLevel(level: Int): Int {
        val n = (level - 1).coerceAtLeast(0)
        return 50 * n * n
    }

    fun levelFor(totalXp: Int): Int {
        val xp = totalXp.coerceAtLeast(0)
        var level = 1
        while (xp >= xpForLevel(level + 1)) level++
        return level
    }

    /** 当前等级内的进度（0f..1f） */
    fun levelProgress(totalXp: Int): Float {
        val xp = totalXp.coerceAtLeast(0)
        val level = levelFor(xp)
        val low = xpForLevel(level)
        val high = xpForLevel(level + 1)
        if (high <= low) return 0f
        return ((xp - low).toFloat() / (high - low).toFloat()).coerceIn(0f, 1f)
    }

    /** 当前等级内已获得 XP / 升级所需 XP */
    fun xpInLevel(totalXp: Int): Pair<Int, Int> {
        val xp = totalXp.coerceAtLeast(0)
        val level = levelFor(xp)
        return (xp - xpForLevel(level)) to (xpForLevel(level + 1) - xpForLevel(level))
    }

    fun todayXp(state: GamifyState, dayKey: String): Int = state.xpByDay[dayKey] ?: 0

    fun isCheckedIn(state: GamifyState, dayKey: String): Boolean = todayXp(state, dayKey) > 0

    fun goalProgress(state: GamifyState, dayKey: String): Float =
        if (state.goalXp <= 0) 1f else (todayXp(state, dayKey).toFloat() / state.goalXp).coerceIn(0f, 1f)

    fun addXp(state: GamifyState, amount: Int, dayKey: String): GamifyState {
        if (amount <= 0) return state
        val map = state.xpByDay.toMutableMap()
        map[dayKey] = (map[dayKey] ?: 0) + amount
        return state.copy(totalXp = state.totalXp + amount, xpByDay = map)
    }

    /** 只保留最近 keepDays 天（含今天）的每日 XP，避免文件无限增长 */
    fun prune(state: GamifyState, dayKeysDescending: List<String>, keepDays: Int = 120): GamifyState {
        if (state.xpByDay.size <= keepDays) return state
        val keep = dayKeysDescending.take(keepDays).toSet()
        return state.copy(xpByDay = state.xpByDay.filterKeys { it in keep })
    }
}