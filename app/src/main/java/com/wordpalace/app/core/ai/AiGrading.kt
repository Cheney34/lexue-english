package com.wordpalace.app.core.ai

/** 造句批改结果（AI 返回 JSON 后解析） */
data class SentenceFeedback(
    val score: Int,
    val corrected: String,
    val comment: String,
    val tips: List<String>,
    val highlights: List<String> = emptyList(),
    val alternatives: List<String> = emptyList(),
    val grammar: String = "",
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

/** 造句题型（2.7 多样化） */
object SentenceTask {
    const val WORD = "word"          // 单词造句
    const val SCENARIO = "scenario"  // 情景造句
    const val TWO_WORDS = "two"      // 双词造句
    const val MEANING = "meaning"    // 看中文释义写英文句子
    val all = listOf(WORD, SCENARIO, TWO_WORDS, MEANING)
    fun label(task: String): String = when (task) {
        SCENARIO -> "情景造句"
        TWO_WORDS -> "双词造句"
        MEANING -> "看中文写英文"
        else -> "单词造句"
    }
}

/** 提示词与解析（纯 JVM 可测：解析用正则，不依赖 org.json） */
object AiGrading {
    const val SYSTEM_TEACHER = "你是一位严谨、友善、幽默的英语老师，讲解用简体中文，输出简洁清晰。"

    private const val JSON_FORMAT = """{"score": 0到100的整数, "corrected": "语法正确、表达自然的改写版本", "comment": "一两句中文点评，具体指出主要问题和亮点，不要套话", "highlights": ["写得好的地方1", "写得好的地方2"], "alternatives": ["更地道或更高阶的表达1", "更地道或更高阶的表达2"], "grammar": "一句话点出本题涉及的关键语法或搭配知识点", "tips": ["改进建议1", "改进建议2"]}"""

    fun sentencePrompt(word: String, sentence: String): String =
        """
请批改下面这个用指定英语单词写的句子。
单词：$word
学生句子：$sentence
请只输出一个 JSON 对象（不要 Markdown 代码块、不要额外解释），格式：
$JSON_FORMAT
评分标准：语法准确性 40%，是否恰当使用目标单词 25%，表达自然度 20%，句式丰富度 15%。
        """.trimIndent()

    /** 2.7：情景造句——在给定生活场景下用目标词写一句话 */
    fun scenarioPrompt(word: String, scene: String, sentence: String): String =
        """
请批改下面这个情景造句题。
目标单词：$word
场景：$scene
学生句子：$sentence
请只输出一个 JSON 对象（不要 Markdown 代码块、不要额外解释），格式：
$JSON_FORMAT
评分标准：语法准确性 35%，目标单词使用是否恰当 20%，句子是否符合场景 25%，表达自然度 20%。
highlights 要指出句子在场景里用得好的地方；alternatives 至少给 1 个更地道的说法。
        """.trimIndent()

    /** 2.7：双词造句——把两个单词写进同一个连贯的句子 */
    fun twoWordPrompt(word1: String, word2: String, sentence: String): String =
        """
请批改下面这个双词造句题。
需要同时使用的两个单词：$word1、$word2
学生句子：$sentence
请只输出一个 JSON 对象（不要 Markdown 代码块、不要额外解释），格式：
$JSON_FORMAT
评分标准：语法准确性 35%，两个词是否都用对 30%，句子连贯有逻辑 20%，表达自然度 15%。
        """.trimIndent()

    /** 2.7：看中文释义写英文句子（批改时告诉 AI 目标词与中文释义） */
    fun meaningPrompt(word: String, meaning: String, sentence: String): String =
        """
请批改下面这道「看中文释义写英文句子」题。
目标单词：$word（中文释义：$meaning）
学生句子：$sentence
请只输出一个 JSON 对象（不要 Markdown 代码块、不要额外解释），格式：
$JSON_FORMAT
评分标准：语法准确性 40%，是否正确使用目标词 30%，表达自然度 20%，句式丰富度 10%。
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
    private val GRAMMAR = Regex(""""grammar"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val TIPS_BLOCK = Regex(""""tips"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
    private val HIGHLIGHTS_BLOCK = Regex(""""highlights"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
    private val ALTERNATIVES_BLOCK = Regex(""""alternatives"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
    private val QUOTED = Regex(""""((?:\\.|[^"\\])*)"""")

    fun parseFeedback(raw: String): SentenceFeedback {
        val text = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        val jsonPart = if (start in 0 until end) text.substring(start, end + 1) else text

        val score = SCORE.find(jsonPart)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 100)
        val corrected = CORRECTED.find(jsonPart)?.groupValues?.getOrNull(1)?.let(::unescape).orEmpty()
        val comment = COMMENT.find(jsonPart)?.groupValues?.getOrNull(1)?.let(::unescape).orEmpty()
        val grammar = GRAMMAR.find(jsonPart)?.groupValues?.getOrNull(1)?.let(::unescape).orEmpty()
        val tips = parseArray(TIPS_BLOCK, jsonPart)
        val highlights = parseArray(HIGHLIGHTS_BLOCK, jsonPart)
        val alternatives = parseArray(ALTERNATIVES_BLOCK, jsonPart)

        return if (score == null) {
            // 模型没按 JSON 回答时，把原文当点评展示，不编造分数
            SentenceFeedback(score = 0, corrected = "", comment = text.take(600), tips = emptyList(), raw = raw)
        } else {
            SentenceFeedback(
                score = score,
                corrected = corrected,
                comment = comment,
                tips = tips,
                highlights = highlights,
                alternatives = alternatives,
                grammar = grammar,
                raw = raw,
            )
        }
    }

    private fun parseArray(pattern: Regex, jsonPart: String): List<String> =
        pattern.find(jsonPart)?.groupValues?.getOrNull(1)
            ?.let { block -> QUOTED.findAll(block).map { unescape(it.groupValues[1]) }.filter { it.isNotBlank() }.toList() }
            ?: emptyList()

    private fun unescape(s: String): String = s
        .replace("\\n", "\n")
        .replace("\\t", "\t")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
        .trim()
}