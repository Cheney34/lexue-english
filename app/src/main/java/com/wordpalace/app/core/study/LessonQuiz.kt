package com.wordpalace.app.core.study

import kotlin.random.Random

enum class QuizKind { ZH, EN, LISTEN }

data class QuizQuestion(
    val word: String,
    val trans: String,
    val phonetic: String,
    val kind: QuizKind,
    val options: List<String>,
    val answer: String,
)

/**
 * 关卡式课程题目生成（2.8）：
 * - 普通课：每课 8 个词，题型交替「英→中」「中→英」，每 4 题插入 1 道听力题（听发音选中文意思）
 * - 听力专项：buildListening() 生成 N 道纯听力四选一题
 * - Boss 关：buildBoss() 从整个单元的词里随机抽 12 题（听力 / 英→中 / 中→英混合）
 * 干扰项优先从同课/同单元单词里取，不够再从词书其余单词补齐。
 */
object LessonQuiz {
    fun build(
        lessonWords: List<WordEntry>,
        extraPool: List<WordEntry>,
        seed: Long = 13L,
    ): List<QuizQuestion> {
        if (lessonWords.isEmpty()) return emptyList()
        val rnd = Random(seed)
        val allSources = (lessonWords + extraPool.shuffled(rnd))
        val out = ArrayList<QuizQuestion>(lessonWords.size)
        lessonWords.forEachIndexed { i, w ->
            val kind = when {
                i % 4 == 3 -> QuizKind.LISTEN
                i % 2 == 0 -> QuizKind.ZH
                else -> QuizKind.EN
            }
            out.add(makeQuestion(w, kind, allSources, rnd))
        }
        return out
    }

    fun buildListening(
        words: List<WordEntry>,
        extraPool: List<WordEntry>,
        count: Int = 10,
        seed: Long = 17L,
    ): List<QuizQuestion> {
        if (words.isEmpty()) return emptyList()
        val rnd = Random(seed)
        val picked = words.shuffled(rnd).take(count)
        val allSources = (picked + extraPool.shuffled(rnd))
        return picked.map { w -> makeQuestion(w, QuizKind.LISTEN, allSources, rnd) }
    }

    fun buildBoss(
        unitWords: List<WordEntry>,
        extraPool: List<WordEntry>,
        count: Int = 12,
        seed: Long = 23L,
    ): List<QuizQuestion> {
        if (unitWords.isEmpty()) return emptyList()
        val rnd = Random(seed)
        val picked = unitWords.distinctBy { it.word }.shuffled(rnd).take(count)
        val allSources = (unitWords.distinctBy { it.word } + extraPool.shuffled(rnd))
        return picked.mapIndexed { i, w ->
            val kind = when {
                i % 3 == 0 -> QuizKind.LISTEN
                i % 2 == 0 -> QuizKind.ZH
                else -> QuizKind.EN
            }
            makeQuestion(w, kind, allSources, rnd)
        }
    }

    private fun makeQuestion(
        w: WordEntry,
        kind: QuizKind,
        sources: List<WordEntry>,
        rnd: Random,
    ): QuizQuestion {
        val answer = if (kind == QuizKind.EN) w.word else w.trans.ifBlank { w.word }
        val distractors = ArrayList<String>()
        for (e in sources) {
            if (e.word == w.word) continue
            val cand = if (kind == QuizKind.EN) e.word else e.trans.ifBlank { e.word }
            if (cand.isBlank() || cand == answer || distractors.contains(cand)) continue
            distractors.add(cand)
            if (distractors.size >= 3) break
        }
        val options = (distractors + answer).shuffled(rnd)
        return QuizQuestion(
            word = w.word,
            trans = w.trans,
            phonetic = w.phonetic,
            kind = kind,
            options = options,
            answer = answer,
        )
    }
}
