package com.wordpalace.app.core.reading

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 分级短文（assets/data/articles.json，15 篇，与本项目原创短文一致） */
data class ArticleKeyword(val w: String, val t: String)

data class Article(
    val id: String,
    val title: String,
    val level: Int,
    val topic: String,
    val summary: String,
    val keywords: List<ArticleKeyword>,
    val body: List<String>,
)

/**
 * 阅读域本地仓库（2.4）：
 * - 短文来自 assets/data/articles.json
 * - 已读 / 收藏状态存 filesDir/reading/state.json（原子写）
 */
object ReadingStore {
    private const val FILE_DIR = "reading"
    private const val FILE_NAME = "state.json"

    private var appContext: Context? = null
    private val lock = Any()

    private val _articles = MutableStateFlow<List<Article>>(emptyList())
    val articles: StateFlow<List<Article>> = _articles

    private val _readIds = MutableStateFlow<Set<String>>(emptySet())
    val readIds: StateFlow<Set<String>> = _readIds

    private val _starIds = MutableStateFlow<Set<String>>(emptySet())
    val starIds: StateFlow<Set<String>> = _starIds

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    fun init(context: Context) {
        if (appContext != null) return
        synchronized(lock) {
            if (appContext != null) return
            val app = context.applicationContext
            appContext = app
            _articles.value = loadArticles(app)
            loadState()
            _ready.value = true
        }
    }

    private fun loadArticles(context: Context): List<Article> {
        return try {
            val text = context.assets.open("data/articles.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONObject(text).optJSONArray("articles") ?: return emptyList()
            val out = ArrayList<Article>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kws = ArrayList<ArticleKeyword>()
                o.optJSONArray("keywords")?.let { ka ->
                    for (j in 0 until ka.length()) {
                        val ko = ka.optJSONObject(j) ?: continue
                        kws.add(ArticleKeyword(ko.optString("w"), ko.optString("t")))
                    }
                }
                val body = ArrayList<String>()
                o.optJSONArray("body")?.let { ba ->
                    for (j in 0 until ba.length()) body.add(ba.optString(j))
                }
                out.add(
                    Article(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        level = o.optInt("level", 1),
                        topic = o.optString("topic"),
                        summary = o.optString("summary"),
                        keywords = kws,
                        body = body,
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun reload() {
        synchronized(lock) { loadState() }
    }

    private fun stateFile(): File =
        File(File(appContext!!.filesDir, FILE_DIR).apply { if (!exists()) mkdirs() }, FILE_NAME)

    private fun loadState() {
        try {
            val f = stateFile()
            if (!f.exists()) return
            val o = JSONObject(f.readText(Charsets.UTF_8))
            _readIds.value = o.optJSONArray("read")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
            _starIds.value = o.optJSONArray("star")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
        } catch (_: Exception) {
        }
    }

    private fun persistLocked() {
        try {
            val o = JSONObject()
                .put("read", JSONArray(_readIds.value.toList()))
                .put("star", JSONArray(_starIds.value.toList()))
            val file = stateFile()
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(o.toString(), Charsets.UTF_8)
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun markRead(id: String) {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                if (id !in _readIds.value) {
                    _readIds.value = _readIds.value + id
                    persistLocked()
                }
            }
        }
    }

    suspend fun toggleStar(id: String) {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val cur = _starIds.value
                _starIds.value = if (id in cur) cur - id else cur + id
                persistLocked()
            }
        }
    }
}