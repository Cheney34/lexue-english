package com.wordpalace.app.core.speech

import kotlin.math.roundToInt

/** 跟读评测结果：score 0..100；letters 为原词每个字母是否读对（用于着色反馈） */
data class PronounceResult(
    val score: Int,
    val letters: List<LetterFeedback>,
    val heard: String,
    val words: List<WordFeedback> = emptyList(),
) {
    val verdict: String
        get() = when {
            score >= 90 -> "发音很准！"
            score >= 75 -> "不错，再清晰一点"
            score >= 50 -> "接近了，再试一次"
            else -> "再听一遍示范，跟着读"
        }
}

data class LetterFeedback(val ch: Char, val ok: Boolean)

data class WordFeedback(val word: String, val ok: Boolean)

/**
 * 发音评测（纯算法，不依赖 Android）：把系统语音识别的英文结果与目标单词做编辑距离对齐，
 * 得分 = (1 - 编辑距离 / 较长长度) × 100；并回溯对齐路径标记每个字母是否命中。
 */
object PronunciationScore {
    private val NON_LETTER = Regex("[^a-z]")

    fun normalize(s: String): String = s.lowercase().replace(NON_LETTER, "")

    fun score(target: String, heard: String): Int = evaluate(target, heard).score

    fun evaluate(target: String, heard: String): PronounceResult {
        val a = normalize(target)
        val b = normalize(heard)
        if (a.isEmpty()) return PronounceResult(0, emptyList(), heard)
        if (b.isEmpty()) return PronounceResult(0, a.map { LetterFeedback(it, false) }, heard)

        val n = a.length
        val m = b.length
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 1..n) dp[i][0] = i
        for (j in 1..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        val matched = BooleanArray(n)
        var i = n
        var j = m
        while (i > 0 && j > 0) {
            when {
                a[i - 1] == b[j - 1] && dp[i][j] == dp[i - 1][j - 1] -> {
                    matched[i - 1] = true
                    i--
                    j--
                }
                dp[i][j] == dp[i - 1][j - 1] + 1 -> {
                    i--
                    j--
                }
                dp[i][j] == dp[i - 1][j] + 1 -> i--
                else -> j--
            }
        }
        val dist = dp[n][m]
        val maxLen = maxOf(n, m)
        val score = ((1.0 - dist.toDouble() / maxLen.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        return PronounceResult(
            score = score,
            letters = a.mapIndexed { idx, ch -> LetterFeedback(ch, matched[idx]) },
            heard = heard,
        )
    }

    /**
     * 2.10：句子跟读评测——按单词对齐（词级编辑距离），得分 = (1 - 编辑距离 / 较长词数) × 100；
     * 返回每个目标单词是否被读出（用于逐词红绿着色）。大小写、标点与多余空格会被忽略。
     */
    fun evaluateSentence(target: String, heard: String): PronounceResult {
        val targetWords = tokenizeWords(target)
        val heardWords = tokenizeWords(heard)
        if (targetWords.isEmpty()) return PronounceResult(0, emptyList(), heard, emptyList())
        if (heardWords.isEmpty()) {
            return PronounceResult(0, emptyList(), heard, targetWords.map { WordFeedback(it, false) })
        }
        val n = targetWords.size
        val m = heardWords.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 1..n) dp[i][0] = i
        for (j in 1..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                val cost = if (targetWords[i - 1].equals(heardWords[j - 1], ignoreCase = true)) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        val matched = BooleanArray(n)
        var i = n
        var j = m
        while (i > 0 && j > 0) {
            when {
                targetWords[i - 1].equals(heardWords[j - 1], ignoreCase = true) && dp[i][j] == dp[i - 1][j - 1] -> {
                    matched[i - 1] = true
                    i--
                    j--
                }
                dp[i][j] == dp[i - 1][j - 1] + 1 -> {
                    i--
                    j--
                }
                dp[i][j] == dp[i - 1][j] + 1 -> i--
                else -> j--
            }
        }
        val dist = dp[n][m]
        val maxLen = maxOf(n, m)
        val score = ((1.0 - dist.toDouble() / maxLen.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        return PronounceResult(
            score = score,
            letters = emptyList(),
            heard = heard,
            words = targetWords.mapIndexed { idx, w -> WordFeedback(w, matched[idx]) },
        )
    }

    private val WORD_TOKEN = Regex("[A-Za-z0-9']+")

    fun tokenizeWords(s: String): List<String> = WORD_TOKEN.findAll(s).map { it.value }.toList()
}