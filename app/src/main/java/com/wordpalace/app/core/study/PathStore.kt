package com.wordpalace.app.core.study

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 学习路径进度（2.7）：按词书保存已完成课程的下标集合，
 * 存 SharedPreferences("lexue_path")，键名 done_<bookId>，值为逗号分隔的下标。
 */
object PathStore {
    private const val PREFS = "lexue_path"
    private const val PREFIX = "done_"
    private var appContext: Context? = null
    private val _all = MutableStateFlow<Map<String, Set<Int>>>(emptyMap())
    val all: StateFlow<Map<String, Set<Int>>> = _all

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        reload()
    }

    @Synchronized
    fun reload() {
        val sp = prefs() ?: return
        val map = HashMap<String, Set<Int>>()
        for ((k, v) in sp.all) {
            if (k.startsWith(PREFIX) && v is String) {
                val bookId = k.removePrefix(PREFIX)
                map[bookId] = v.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it >= 0 }.toSet()
            }
        }
        _all.value = map
    }

    fun doneFor(bookId: String): Set<Int> = _all.value[bookId] ?: emptySet()

    @Synchronized
    fun complete(bookId: String, index: Int) {
        val next = doneFor(bookId) + index
        _all.value = _all.value + (bookId to next)
        prefs()?.edit()?.putString(PREFIX + bookId, next.sorted().joinToString(","))?.apply()
    }

    @Synchronized
    fun reset(bookId: String) {
        _all.value = _all.value + (bookId to emptySet())
        prefs()?.edit()?.remove(PREFIX + bookId)?.apply()
    }

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
