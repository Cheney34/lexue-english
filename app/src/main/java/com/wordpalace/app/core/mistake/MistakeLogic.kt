package com.wordpalace.app.core.mistake

/** 错题本条目：记录错过的单词、错误次数、连续答对次数（答对 2 次移出错题本） */
data class MistakeEntry(
    val word: String,
    val trans: String = "",
    val phonetic: String = "",
    val wrongCount: Int = 0,
    val correctStreak: Int = 0,
    val lastWrong: Long = 0L,
    val lastSource: String = "",
)

/** 错题本纯逻辑（可单测）：记错、答对（连续 2 次移出）、手动移除 */
object MistakeLogic {
    const val MASTER_STREAK = 2

    fun recordWrong(
        list: List<MistakeEntry>,
        word: String,
        trans: String = "",
        phonetic: String = "",
        source: String = "",
        now: Long = System.currentTimeMillis(),
    ): List<MistakeEntry> {
        val w = word.trim()
        if (w.isEmpty()) return list
        val key = w.lowercase()
        val existing = list.firstOrNull { it.word.lowercase() == key }
        return if (existing != null) {
            list.map {
                if (it.word.lowercase() == key) it.copy(
                    trans = trans.ifBlank { it.trans },
                    phonetic = phonetic.ifBlank { it.phonetic },
                    wrongCount = it.wrongCount + 1,
                    correctStreak = 0,
                    lastWrong = now,
                    lastSource = source.ifBlank { it.lastSource },
                ) else it
            }
        } else {
            list + MistakeEntry(
                word = w,
                trans = trans,
                phonetic = phonetic,
                wrongCount = 1,
                correctStreak = 0,
                lastWrong = now,
                lastSource = source,
            )
        }
    }

    /** 答对一次：不在错题本里原样返回；连续答对达到 MASTER_STREAK 次则移出错题本 */
    fun recordCorrect(list: List<MistakeEntry>, word: String): List<MistakeEntry> {
        val key = word.trim().lowercase()
        if (key.isEmpty() || list.none { it.word.lowercase() == key }) return list
        val out = ArrayList<MistakeEntry>(list.size)
        for (e in list) {
            if (e.word.lowercase() == key) {
                val next = e.correctStreak + 1
                if (next < MASTER_STREAK) out.add(e.copy(correctStreak = next))
            } else {
                out.add(e)
            }
        }
        return out
    }

    fun remove(list: List<MistakeEntry>, word: String): List<MistakeEntry> =
        list.filterNot { it.word.equals(word.trim(), ignoreCase = true) }

    /** 按最近错误时间倒序 */
    fun sorted(list: List<MistakeEntry>): List<MistakeEntry> = list.sortedByDescending { it.lastWrong }
}
