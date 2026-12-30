package com.wordpalace.app.core.content

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class Quote(val text: String, val zh: String, val author: String)
data class Fact(val title: String, val body: String)
data class HistoryEvent(val year: Int, val text: String)

/** 某一天的公共内容（每日美句 / 每日知识 / 历史上的今天） */
data class DailyPack(
    val quote: Quote?,
    val fact: Fact?,
    val history: List<HistoryEvent>,
)

/**
 * 公共内容（离线打包在 assets/data）：
 * - quotes.json：40 条双语名言，按一年中的第几天轮换
 * - facts.json：40 条百科小知识，按天轮换
 * - history_today.json：366 天的「历史上的今天」条目（筛选过的科技/文化/体育事件，数据源见 docs/adr）
 */
object DailyContent {
    private var loaded = false
    private var quotes: List<Quote> = emptyList()
    private var facts: List<Fact> = emptyList()
    private var history: Map<String, List<HistoryEvent>> = emptyMap()

    @Synchronized
    fun load(context: Context) {
        if (loaded) return
        try {
            val assets = context.applicationContext.assets
            quotes = try {
                val arr = JSONArray(assets.open("data/quotes.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Quote(o.optString("t"), o.optString("zh"), o.optString("a"))
                }
            } catch (_: Exception) {
                emptyList()
            }
            facts = try {
                val arr = JSONArray(assets.open("data/facts.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Fact(o.optString("title"), o.optString("body"))
                }
            } catch (_: Exception) {
                emptyList()
            }
            history = try {
                val root = JSONObject(assets.open("data/history_today.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
                val map = HashMap<String, List<HistoryEvent>>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val arr = root.optJSONArray(k) ?: continue
                    val list = ArrayList<HistoryEvent>(arr.length())
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val y = o.optString("y", "").toIntOrNull() ?: continue
                        val t = o.optString("t", "")
                        if (t.isNotEmpty()) list.add(HistoryEvent(y, t))
                    }
                    map[k] = list
                }
                map
            } catch (_: Exception) {
                emptyMap()
            }
        } catch (_: Exception) {
        }
        loaded = true
    }

    fun packFor(date: LocalDate = LocalDate.now()): DailyPack {
        val idx = (date.dayOfYear - 1).coerceAtLeast(0)
        val key = String.format("%02d%02d", date.monthValue, date.dayOfMonth)
        return DailyPack(
            quote = if (quotes.isEmpty()) null else quotes[idx % quotes.size],
            fact = if (facts.isEmpty()) null else facts[idx % facts.size],
            history = history[key] ?: emptyList(),
        )
    }
}