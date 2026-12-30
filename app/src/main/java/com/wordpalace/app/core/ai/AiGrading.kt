package com.wordpalace.app.core.ai

/** 造句批改结果（AI 返回 JSON 后解析） */
data class SentenceFeedback(
    val score: Int,
    val corrected: String,
    val comment: String,
    val tips: List<String>,
    val raw: String = "",
) {
    val verdict: String
        get() = when {
            score >= 90 -> "写得很棒！"
            score >= 75 -> "不错，小改一下更自然"
            score >= 60 -> "基本表意清楚，有语法可改进"
            else -> "继续加油，先看修改建议"
        }
}

/** 提示词与解析（纯 JVM 可测：解析用正则，不依赖 org.json） */
object AiGrading {
    const val SYSTEM_TEACHER = "你是一位严谨、友善的英语老师，讲解用简体中文，输出简洁清晰。"

    fun sentencePrompt(word: String, sentence: String): String =
        """
请批改下面这个用指定英语单词写的句子。
单词：$word
学生句子：$sentence
请只输出一个 JSON 对象（不要 Markdown 代码块、不要额外解释），格式：
{"score": 0到100的整数, "corrected": "语法正确、表达自然的改写版本", "comment": "一两句中文点评，指出主要问题", "tips": ["改进建议1", "改进建议2"]}
评分标准：语法准确性 50%，是否恰当使用目标单词 25%，表达自然度 25%。
        """.trimIndent()

    fun wordPrompt(word: String): String =
        """
请讲解英语单词「$word」：
1. 词性与核心释义
2. 3 个实用例句（英文 + 中文翻译）
3. 记忆方法或词根词缀
用简洁的 Markdown 列表输出，中文讲解，总字数不超过 220 字。
        """.trimIndent()

    /** 2.4：阅读文章 / RSS 摘要的 AI 翻译（只输出译文） */
    fun translationPrompt(text: String): String =
        """
请把下面这段英语内容翻译成自然流畅的简体中文，保留段落结构；只输出译文，不要任何解释或前后缀：

$text
        """.trimIndent()

    /** 2.3：把 OCR / 草稿整理成可复习的文库笔记（结果作为草稿展示，用户确认后才保存） */
    fun libraryPrompt(text: String): String =
        """
请把下面这段 OCR 识别出的学习笔记整理成清晰、可复习的笔记：
- 修正明显的 OCR 断词 / 错字（不确定的地方保留原样，不要编造）
- 第一行写「标题：…」
- 用分点提炼要点与关键词；如有英文生词或例句，整理成「生词表」
- 用简洁的 Markdown 输出，不要额外解释

原始文本：
$text
        """.trimIndent()

    private val SCORE = Regex(""""score"\s*:\s*(\d{1,3})""")
    private val CORRECTED = Regex(""""corrected"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val COMMENT = Regex(""""comment"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val TIPS_BLOCK = Regex(""""tips"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
    private val QUOTED = Regex(""""((?:\\.|[^"\\])*)"""")

    fun parseFeedback(raw: String): SentenceFeedback {
        val text = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        val jsonPart = if (start in 0 until end) text.substring(start, end + 1) else text

        val score = SCORE.find(jsonPart)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 100)
        val corrected = CORRECTED.find(jsonPart)?.groupValues?.getOrNull(1)?.let(::unescape).orEmpty()
        val comment = COMMENT.find(jsonPart)?.groupValues?.getOrNull(1)?.let(::unescape).orEmpty()
        val tips = TIPS_BLOCK.find(jsonPart)?.groupValues?.getOrNull(1)
            ?.let { block -> QUOTED.findAll(block).map { unescape(it.groupValues[1]) }.filter { it.isNotBlank() }.toList() }
            ?: emptyList()

        return if (score == null) {
            // 模型没按 JSON 回答时，把原文当点评展示，不编造分数
            SentenceFeedback(score = 0, corrected = "", comment = text.take(600), tips = emptyList(), raw = raw)
        } else {
            SentenceFeedback(score = score, corrected = corrected, comment = comment, tips = tips, raw = raw)
        }
    }

    private fun unescape(s: String): String = s
        .replace("\\n", "\n")
        .replace("\\t", "\t")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
        .trim()
}