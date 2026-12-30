package com.wordpalace.app.core.mistake

data class MistakeSummary(
    val total: Int,
    val totalWrong: Int,
    val bySource: List<Pair<String, Int>>,
    val top: List<MistakeEntry>,
    val pending: Int,
)

/** 错题总结汇总纯逻辑（2.9）：总错题数、累计错误次数、来源分布、最容易错 Top3、待巩固数量 */
object MistakeSummaryLogic {
    fun summarize(list: List<MistakeEntry>): MistakeSummary {
        if (list.isEmpty()) return MistakeSummary(0, 0, emptyList(), emptyList(), 0)
        val bySource = list.groupingBy { it.lastSource.ifBlank { "其他" } }.eachCount()
            .toList().sortedByDescending { it.second }
        return MistakeSummary(
            total = list.size,
            totalWrong = list.sumOf { it.wrongCount },
            bySource = bySource,
            top = list.sortedByDescending { it.wrongCount }.take(3),
            pending = list.count { it.correctStreak == 0 },
        )
    }
}
