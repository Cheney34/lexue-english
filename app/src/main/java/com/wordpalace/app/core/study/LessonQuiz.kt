package com.wordpalace.app.core.study

import kotlin.random.Random

enum class QuizKind { ZH, EN }

data class QuizQuestion(
    val word: String,
    val trans: String,
    val phonetic: String,
    val kind: QuizKind,
    val options: List<String>,
    val answer: String,
)

/**
 * 关卡式课程题目生成（2.7，多邻国风格）：
 * 每节课的词交替出「英→中」和「中→英」四选一题；干扰项优先从同课单词里取，数量不够再从词书其余单词补齐。
 */
object LessonQuiz {
    fun build(
        lessonWords: List<WordEntry>,
        extraPool: List<WordEntry>,
        seed: Long = 13L,
    ): List<QuizQuestion> {
        if (lessonWords.isEmpty()) return emptyList()
        val rnd = Random(seed)
        val out = ArrayList<QuizQuestion>(lessonWords.size)
        lessonWords.forEachIndexed { i, w ->
            val kind = if (i % 2 == 0) QuizKind.ZH else QuizKind.EN
            val answer = if (kind == QuizKind.ZH) w.trans.ifBlank { w.word } else w.word
            val distractors = ArrayList<String>()
            val sources = (lessonWords + extraPool.shuffled(rnd)).asSequence()
            for (e in sources) {
                val cand = if (kind == QuizKind.ZH) e.trans.ifBlank { e.word } else e.word
                if (cand.isBlank() || cand == answer || distractors.contains(cand)) continue
                distractors.add(cand)
                if (distractors.size >= 3) break
            }
            val options = (distractors + answer).shuffled(rnd)
            out.add(
                QuizQuestion(
                    word = w.word,
                    trans = w.trans,
                    phonetic = w.phonetic,
                    kind = kind,
                    options = options,
                    answer = answer,
                )
            )
        }
        return out
    }
}
