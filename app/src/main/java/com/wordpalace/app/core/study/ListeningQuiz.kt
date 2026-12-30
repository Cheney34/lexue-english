package com.wordpalace.app.core.study

import com.wordpalace.app.core.content.ReciteSentence
import kotlin.random.Random

enum class ListenMode(val label: String) {
    WORD("听单词"),
    SENTENCE_MEANING("听句子选意思"),
    SENTENCE_CLOZE("听句子填词"),
}

/** 统一的听力题模型（2.9）：单词题与句子题共用 */
data class ListenQuizItem(
    val mode: ListenMode,
    val audio: String,        // TTS 朗读内容
    val prompt: String,       // 题目提示 / 挖空句子
    val answer: String,
    val options: List<String>,
    val explanation: String,  // 答完后展示的答案说明
)

/** 句子听力组卷纯逻辑（2.9）：听句子选意思、听句子填词（挖空） */
object ListeningQuiz {
    private val STOP = setOf(
        "the", "and", "for", "you", "your", "with", "that", "this", "are", "was", "were", "have", "has", "had",
        "will", "would", "can", "could", "not", "but", "from", "about", "when", "what", "how", "than", "more",
        "most", "one", "some", "any", "all", "every", "there", "their", "them", "then", "also", "only", "just",
        "very", "too", "into", "over", "after", "before", "because", "while", "where", "who", "which", "why",
        "its", "it's", "our", "out", "off", "two", "may", "might", "should", "must", "been", "being", "does",
        "did", "doing", "each", "other", "such", "own", "same", "so", "up", "down", "no", "yes", "if", "or",
    )
    private val WORD = Regex("[A-Za-z]+")

    fun candidateWords(en: String): List<String> =
        WORD.findAll(en).map { it.value }
            .filter { it.length >= 3 && it.lowercase() !in STOP }
            .distinctBy { it.lowercase() }
            .toList()

    fun sentenceMeaning(sentences: List<ReciteSentence>, count: Int = 10, seed: Long = 11L): List<ListenQuizItem> {
        if (sentences.isEmpty()) return emptyList()
        val rnd = Random(seed)
        val picked = sentences.shuffled(rnd).take(count)
        val allZh = sentences.map { it.zh }.distinct()
        return picked.map { s ->
            val distractors = ArrayList<String>()
            for (cand in allZh.shuffled(rnd)) {
                if (cand == s.zh || distractors.contains(cand)) continue
                distractors.add(cand)
                if (distractors.size >= 3) break
            }
            ListenQuizItem(
                mode = ListenMode.SENTENCE_MEANING,
                audio = s.en,
                prompt = "听句子，选择正确的中文意思",
                answer = s.zh,
                options = (distractors + s.zh).shuffled(rnd),
                explanation = "${s.en}\n${s.zh}",
            )
        }
    }

    fun sentenceCloze(
        sentences: List<ReciteSentence>,
        extraWords: List<String> = emptyList(),
        count: Int = 10,
        seed: Long = 19L,
    ): List<ListenQuizItem> {
        if (sentences.isEmpty()) return emptyList()
        val rnd = Random(seed)
        val allCands = sentences.flatMap { candidateWords(it.en) }.distinctBy { it.lowercase() }
        val extraPool = (extraWords + allCands).map { it.trim() }.filter { it.isNotEmpty() && it.lowercase() !in STOP && it.length >= 3 }
        val out = ArrayList<ListenQuizItem>()
        for (s in sentences.shuffled(rnd)) {
            if (out.size >= count) break
            val cands = candidateWords(s.en)
            if (cands.isEmpty()) continue
            val missing = cands[rnd.nextInt(cands.size)]
            val blanked = s.en.replaceFirst(Regex("(?i)\\b" + Regex.escape(missing) + "\\b"), "______")
            if (blanked == s.en) continue
            val distractors = ArrayList<String>()
            for (cand in extraPool.shuffled(rnd)) {
                if (cand.equals(missing, ignoreCase = true) || distractors.any { it.equals(cand, ignoreCase = true) }) continue
                distractors.add(cand)
                if (distractors.size >= 3) break
            }
            out.add(
                ListenQuizItem(
                    mode = ListenMode.SENTENCE_CLOZE,
                    audio = s.en,
                    prompt = blanked,
                    answer = missing,
                    options = (distractors + missing).shuffled(rnd),
                    explanation = "完整句子：${s.en}\n答案：$missing · ${s.zh}",
                )
            )
        }
        return out
    }
}
