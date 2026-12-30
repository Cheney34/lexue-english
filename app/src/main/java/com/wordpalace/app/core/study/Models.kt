package com.wordpalace.app.core.study

// 学习域数据模型：字段与旧版 store.js（IndexedDB cards/daily、wp.settings）逐项对齐，
// 这样 1.x 的旧数据迁移进来后语义不变。

const val STATE_NEW = "new"
const val STATE_LEARNING = "learning"
const val STATE_REVIEW = "review"

/** 单词卡（对应旧版 cards store；id = word.lowercase()） */
data class Card(
    val id: String,
    val word: String,
    val phonetic: String = "",
    val trans: String = "",
    val note: String = "",
    val source: String = "manual",      // manual / book / palace
    val bookId: String = "",
    val imageIds: List<String> = emptyList(),
    val palaceId: String = "",
    val ease: Double = 2.5,
    val interval: Int = 0,              // 间隔天数
    val reps: Int = 0,                  // 连续答对次数
    val lapses: Int = 0,                // 遗忘次数
    val state: String = STATE_NEW,      // new / learning / review
    val due: Long = 0L,                 // 下次到期 epoch ms
    val lastReview: Long = 0L,
    val createdAt: Long = 0L,
)

/** 每日学习统计（对应旧版 daily store，d = 本地日期 YYYY-MM-DD） */
data class DailyRow(
    val d: String,
    val reviewed: Int = 0,
    val learned: Int = 0,
    val correct: Int = 0,
)

/** 学习设置（旧版 DEFAULT_SETTINGS 中与学习直接相关的子集） */
data class StudySettings(
    val bookId: String = "cet4",
    val dailyNew: Int = 20,
    val dailyLimit: Int = 120,
    val autoSpeak: Boolean = true,
)

/** 内置词书元信息（assets/data/books.json） */
data class BookInfo(
    val id: String,
    val name: String,
    val desc: String,
    val color: String,
    val order: Int,
    val count: Int,
)

/** 离线词库词条（words.json 列式数据按行还原） */
data class WordEntry(
    val i: Int,
    val word: String,
    val phonetic: String,
    val trans: String,
    val tag: String,
    val rank: Int,
)

/** 词卡统计（对应旧版 cardStats；mastered 口径 = interval >= 21） */
data class CardStats(
    val total: Int = 0,
    val newCount: Int = 0,
    val learning: Int = 0,
    val review: Int = 0,
    val mastered: Int = 0,
    val due: Int = 0,
)

/** 近 N 天每日复习量（对应旧版 recentDaily） */
data class DailyPoint(
    val d: String,
    val label: String,
    val reviewed: Int,
    val learned: Int,
)

/** 状态标签（与旧版生词本口径一致：interval >= 21 视为已掌握） */
fun cardStateLabel(c: Card): String = when {
    c.interval >= 21 -> "已掌握"
    c.state == STATE_NEW -> "新词"
    c.state == STATE_LEARNING -> "巩固中"
    else -> "复习中"
}
