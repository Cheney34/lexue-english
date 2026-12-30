package com.wordpalace.app.core.mistake

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 错题本持久化（2.8）：filesDir/mistakes/items.json，原子写。
 * 复习 / 拼写 / 学习路径 / 听力答错时调用 recordWrong；答对调用 recordCorrect（连续 2 次移出错题本）。
 */
object MistakeStore {
    private val lock = Any()
    private var appContext: Context? = null
    private val _items = MutableStateFlow<List<MistakeEntry>>(emptyList())
    val items: StateFlow<List<MistakeEntry>> = _items

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        reload()
    }

    fun reload() {
        val ctx = appContext ?: return
        val loaded = try {
            val f = file(ctx)
            if (f.exists()) parse(f.readText(Charsets.UTF_8)) else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        synchronized(lock) { _items.value = loaded }
    }

    fun recordWrong(word: String, trans: String = "", phonetic: String = "", source: String = "") {
        val ctx = appContext ?: return
        synchronized(lock) {
            val next = MistakeLogic.recordWrong(_items.value, word, trans, phonetic, source)
            _items.value = next
            persist(ctx, next)
        }
    }

    fun recordCorrect(word: String) {
        val ctx = appContext ?: return
        synchronized(lock) {
            val next = MistakeLogic.recordCorrect(_items.value, word)
            if (next != _items.value) {
                _items.value = next
                persist(ctx, next)
            }
        }
    }

    fun remove(word: String) {
        val ctx = appContext ?: return
        synchronized(lock) {
            val next = MistakeLogic.remove(_items.value, word)
            _items.value = next
            persist(ctx, next)
        }
    }

    fun clear() {
        val ctx = appContext ?: return
        synchronized(lock) {
            _items.value = emptyList()
            persist(ctx, emptyList())
        }
    }

    private fun file(ctx: Context): File {
        val dir = File(ctx.filesDir, "mistakes")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "items.json")
    }

    private fun persist(ctx: Context, list: List<MistakeEntry>) {
        try {
            val arr = JSONArray()
            for (e in list) {
                arr.put(
                    JSONObject()
                        .put("word", e.word)
                        .put("trans", e.trans)
                        .put("phonetic", e.phonetic)
                        .put("wrongCount", e.wrongCount)
                        .put("correctStreak", e.correctStreak)
                        .put("lastWrong", e.lastWrong)
                        .put("lastSource", e.lastSource)
                )
            }
            val root = JSONObject().put("v", 1).put("items", arr).toString()
            val f = file(ctx)
            val tmp = File(f.parentFile, "items.json.tmp")
            tmp.writeText(root, Charsets.UTF_8)
            if (f.exists()) f.delete()
            if (!tmp.renameTo(f)) {
                f.writeText(root, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun parse(text: String): List<MistakeEntry> {
        val arr = JSONObject(text).optJSONArray("items") ?: return emptyList()
        val out = ArrayList<MistakeEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val w = o.optString("word", "").trim()
            if (w.isEmpty()) continue
            out.add(
                MistakeEntry(
                    word = w,
                    trans = o.optString("trans", ""),
                    phonetic = o.optString("phonetic", ""),
                    wrongCount = o.optInt("wrongCount", 1),
                    correctStreak = o.optInt("correctStreak", 0),
                    lastWrong = o.optLong("lastWrong", 0L),
                    lastSource = o.optString("lastSource", ""),
                )
            )
        }
        return out
    }
}
