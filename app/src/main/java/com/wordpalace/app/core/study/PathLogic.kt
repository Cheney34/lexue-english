package com.wordpalace.app.core.study

/** 学习路径的一节课：把当前词书的词按每课 [PathLogic.LESSON_SIZE] 个切分 */
data class PathLesson(val index: Int, val unit: Int, val words: List<String>)

/**
 * 多邻国风格学习路径的纯逻辑（可单测）：
 * 词书单词按 8 个/课切分，每 5 课为 1 个单元；默认展示前 40 课。
 * 解锁规则：第 1 课始终解锁，其余课程需完成上一课才解锁（已完成的课也可以重玩）。
 */
object PathLogic {
    const val LESSON_SIZE = 8
    const val LESSONS_PER_UNIT = 5
    const val MAX_LESSONS = 40

    fun lessons(
        words: List<String>,
        lessonSize: Int = LESSON_SIZE,
        maxLessons: Int = MAX_LESSONS,
    ): List<PathLesson> {
        val clean = words.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) return emptyList()
        return clean.chunked(lessonSize).take(maxLessons).mapIndexed { i, chunk ->
            PathLesson(index = i, unit = i / LESSONS_PER_UNIT + 1, words = chunk)
        }
    }

    /** 每个单元的最后一课（第 5、10、15… 课）是 Boss 关 */
    fun isBoss(index: Int): Boolean = index >= 0 && index % LESSONS_PER_UNIT == LESSONS_PER_UNIT - 1

    fun isUnlocked(index: Int, done: Set<Int>): Boolean = index == 0 || index in done || (index - 1) in done

    /** 当前应学的课：第一节尚未完成的课；全部完成返回 -1 */
    fun current(done: Set<Int>, total: Int): Int = (0 until total).firstOrNull { it !in done } ?: -1

    fun doneCount(done: Set<Int>, total: Int): Int = (0 until total).count { it in done }

    fun progressPercent(done: Set<Int>, total: Int): Int =
        if (total <= 0) 0 else (doneCount(done, total) * 100) / total

    fun unitCount(lessons: List<PathLesson>): Int = lessons.maxOfOrNull { it.unit } ?: 0
}
