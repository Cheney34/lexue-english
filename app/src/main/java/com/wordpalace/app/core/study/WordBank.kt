package com.wordpalace.app.core.study

import android.content.Context
import org.json.JSONObject

/**
 * 离线词库 + 内置词书：直接读 APK assets 里的 data/words.json（26,202 词）与 data/books.json。
 * 行为对齐旧版 dict.js：lookup / lemma（屈折还原）/ inBook / bookEntries / search / tagNames。
 */
class WordBank private constructor(
    val count: Int,
    private val words: Array<String>,
    private val phonetics: Array<String>,
    private val trans: Array<String>,
    private val tags: Array<String>,
    private val ranks: IntArray,
    private val index: Map<String, Int>,
) {
    private val lemmaCache = HashMap<String, WordEntry?>()
    private val bookCache = HashMap<String, List<WordEntry>>()

    fun entryAt(i: Int): WordEntry? {
        if (i < 0 || i >= words.size) return null
        return WordEntry(
            i = i,
            word = words[i],
            phonetic = phonetics[i].ifEmpty { "" },
            trans = trans[i].ifEmpty { "" },
            tag = tags[i].ifEmpty { "" },
            rank = ranks[i],
        )
    }

    private val cleanRegex = Regex("[^a-z'\\-]")

    /** 与 dict.js lookup 一致：转小写、去掉非 [a-z'-] 字符后查精确词条 */
    fun lookup(word: String): WordEntry? {
        if (word.isEmpty()) return null
        val w = word.lowercase().replace(cleanRegex, "")
        if (w.isEmpty()) return null
        val i = index[w] ?: return null
        return entryAt(i)
    }

    /** 简易词形还原（ies/es/s/ing/ed/er/est + 双写辅音），与 dict.js lemma 逐条一致 */
    fun lemma(word: String): WordEntry? {
        if (word.isEmpty()) return null
        val w = word.lowercase()
        lemmaCache[w]?.let { return it }
        if (lemmaCache.containsKey(w)) return lemmaCache[w]
        lookup(w)?.let { lemmaCache[w] = it; return it }
        val cands = ArrayList<String>()
        if (w.endsWith("ies")) cands.add(w.dropLast(3) + "y")
        if (w.endsWith("es")) cands.add(w.dropLast(2))
        if (w.endsWith("s")) cands.add(w.dropLast(1))
        if (w.endsWith("ing")) {
            val stem = w.dropLast(3)
            cands.add(stem)
            cands.add(stem + "e")
            if (Regex("([bdgklmnprt])\\1ing$").containsMatchIn(w)) cands.add(w.dropLast(4))
        }
        if (w.endsWith("ed")) {
            cands.add(w.dropLast(2))
            cands.add(w.dropLast(1))
            if (Regex("([bdgklmnprt])\\1ed$").containsMatchIn(w)) cands.add(w.dropLast(3))
        }
        if (w.endsWith("er")) { cands.add(w.dropLast(2)); cands.add(w.dropLast(1)) }
        if (w.endsWith("est")) { cands.add(w.dropLast(3)); cands.add(w.dropLast(2)) }
        for (c in cands) {
            val e = lookup(c)
            if (e != null) { lemmaCache[w] = e; return e }
        }
        lemmaCache[w] = null
        return null
    }

    /** 与 dict.js inBook 一致（自定义词书不在本版迁移范围） */
    fun inBook(e: WordEntry, bookId: String): Boolean {
        if (bookId.isEmpty() || bookId == "all") return true
        if (bookId == "core") return e.rank in 1..3000
        val ch = BOOK_TAG[bookId] ?: return true
        return e.tag.indexOf(ch) >= 0
    }

    fun bookEntries(bookId: String): List<WordEntry> {
        bookCache[bookId]?.let { return it }
        val out = ArrayList<WordEntry>()
        for (i in words.indices) {
            val e = entryAt(i) ?: continue
            if (inBook(e, bookId)) out.add(e)
        }
        bookCache[bookId] = out
        return out
    }

    /** 与 dict.js search 同序：前缀 → 中文释义包含 → 包含兜底 */
    fun search(query: String, bookId: String = "all", limit: Int = 40): List<WordEntry> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val lower = q.lowercase()
        val out = ArrayList<WordEntry>()
        val seen = HashSet<String>()
        for (i in words.indices) {
            if (out.size >= limit) break
            val w = words[i]
            if (!w.startsWith(lower)) continue
            val e = entryAt(i) ?: continue
            if (!inBook(e, bookId)) continue
            if (!seen.add(w)) continue
            out.add(e)
        }
        if (q.any { it in '\u4e00'..'\u9fa5' }) {
            for (j in words.indices) {
                if (out.size >= limit) break
                val t = trans[j]
                if (t.isEmpty() || !t.contains(q)) continue
                val e = entryAt(j) ?: continue
                if (!inBook(e, bookId)) continue
                if (!seen.add(e.word)) continue
                out.add(e)
            }
        }
        if (out.size < limit) {
            for (k in words.indices) {
                if (out.size >= limit) break
                val wk = words[k]
                if (!wk.contains(lower)) continue
                val e = entryAt(k) ?: continue
                if (!inBook(e, bookId)) continue
                if (!seen.add(wk)) continue
                out.add(e)
            }
        }
        return out
    }

    fun tagNames(tag: String): List<String> = tag.mapNotNull { TAG_NAME[it] }

    companion object {
        private val BOOK_TAG = mapOf(
            "zk" to 'z', "gk" to 'g', "cet4" to '4', "cet6" to '6', "ky" to 'k',
            "ielts" to 'i', "toefl" to 't', "gre" to 'r', "oxford" to 'o',
        )
        private val TAG_NAME = mapOf(
            'z' to "中考", 'g' to "高考", '4' to "四级", '6' to "六级", 'k' to "考研",
            'i' to "雅思", 't' to "托福", 'r' to "GRE", 'o' to "牛津核心", 'c' to "柯林斯",
        )

        fun load(context: Context): WordBank {
            val text = context.assets.open("data/words.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(text)
            val wArr = root.getJSONArray("w")
            val pArr = root.optJSONArray("p")
            val tArr = root.optJSONArray("t")
            val gArr = root.optJSONArray("g")
            val rArr = root.optJSONArray("r")
            val n = wArr.length()
            val words = Array(n) { wArr.getString(it) }
            val phonetics = Array(n) { pArr?.optString(it) ?: "" }
            val trans = Array(n) { tArr?.optString(it) ?: "" }
            val tags = Array(n) { gArr?.optString(it) ?: "" }
            val ranks = IntArray(n) { rArr?.optInt(it, 0) ?: 0 }
            val index = HashMap<String, Int>(n * 2)
            for (i in 0 until n) index[words[i]] = i
            return WordBank(n, words, phonetics, trans, tags, ranks, index)
        }

        fun loadBooks(context: Context): List<BookInfo> {
            return try {
                val text = context.assets.open("data/books.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                val arr = JSONObject(text).getJSONArray("books")
                val out = ArrayList<BookInfo>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out.add(
                        BookInfo(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            desc = o.optString("desc"),
                            color = o.optString("color", "#3d5a80"),
                            order = o.optInt("order", i + 1),
                            count = o.optInt("count", 0),
                        )
                    )
                }
                out.sortedBy { it.order }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
