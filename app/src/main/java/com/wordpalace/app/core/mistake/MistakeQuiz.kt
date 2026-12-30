package com.wordpalace.app.core.mistake

import kotlin.random.Random

enum class MistakeQuizKind { CHOICE, LISTEN, SPELL }

data class MistakeQuizQuestion(
    val entry: MistakeEntry,
    val kind: MistakeQuizKind,
    val options: List<String>,
    val answer: String,
)

/** 错题综合练习组卷（2.9）：选意思 / 听音选义 / 看中文拼写 三种题型轮换，最多 20 题 */
object MistakeQuiz {
    fun build(
        entries: List<MistakeEntry>,
        extraTrans: List<String>,
        seed: Long = 7L,
    ): List<MistakeQuizQuestion> {
        val usable = entries.filter { it.word.isNotBlank() && it.trans.isNotBlank() }.take(20)
        if (usable.isEmpty()) return emptyList()
        val rnd = Random(seed)
        return usable.mapIndexed { i, e ->
            val kind = when (i % 3) {
                0 -> MistakeQuizKind.CHOICE
                1 -> MistakeQuizKind.LISTEN
                else -> MistakeQuizKind.SPELL
            }
            if (kind == MistakeQuizKind.SPELL) {
                MistakeQuizQuestion(e, kind, emptyList(), e.word)
            } else {
                val distractors = ArrayList<String>()
                for (cand in usable.map { it.trans } + extraTrans) {
                    if (cand.isBlank() || cand == e.trans || distractors.contains(cand)) continue
                    distractors.add(cand)
                    if (distractors.size >= 3) break
                }
                MistakeQuizQuestion(e, kind, (distractors + e.trans).shuffled(rnd), e.trans)
            }
        }
    }
}
