package com.wordpalace.app.core.library

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 个人文库笔记：OCR 识别 / AI 整理 / 手写新建统一存这里 */
data class LibraryNote(
    val id: String,
    val title: String,
    val content: String,
    val source: String = "manual",   // manual / ocr / ai
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/**
 * 个人文库本地仓库：filesDir/library/notes.json（原子写）。
 * 2.3：只做本地存储；备份导出在后续版本接入。
 */
object LibraryStore {
    private const val FILE_DIR = "library"
    private const val FILE_NAME = "notes.json"

    private var appContext: Context? = null
    private val lock = Any()
    private var seq = 0

    private val _notes = MutableStateFlow<List<LibraryNote>>(emptyList())
    val notes: StateFlow<List<LibraryNote>> = _notes

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    fun init(context: Context) {
        if (appContext != null) return
        synchronized(lock) {
            if (appContext != null) return
            appContext = context.applicationContext
            _notes.value = load()
            _ready.value = true
        }
    }

    fun reload() {
        synchronized(lock) { _notes.value = load() }
    }

    private fun dir(): File = File(appContext!!.filesDir, FILE_DIR).apply { if (!exists()) mkdirs() }

    private fun load(): List<LibraryNote> {
        val f = File(dir(), FILE_NAME)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONObject(f.readText(Charsets.UTF_8)).optJSONArray("notes") ?: return emptyList()
            val out = ArrayList<LibraryNote>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                if (id.isEmpty()) continue
                out.add(
                    LibraryNote(
                        id = id,
                        title = o.optString("title", ""),
                        content = o.optString("content", ""),
                        source = o.optString("source", "manual"),
                        createdAt = o.optLong("createdAt", 0L),
                        updatedAt = o.optLong("updatedAt", 0L),
                    )
                )
            }
            out.sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistLocked(list: List<LibraryNote>) {
        try {
            val arr = JSONArray()
            for (n in list) {
                arr.put(
                    JSONObject()
                        .put("id", n.id)
                        .put("title", n.title)
                        .put("content", n.content)
                        .put("source", n.source)
                        .put("createdAt", n.createdAt)
                        .put("updatedAt", n.updatedAt)
                )
            }
            val file = File(dir(), FILE_NAME)
            val tmp = File(dir(), "$FILE_NAME.tmp")
            tmp.writeText(JSONObject().put("v", 1).put("notes", arr).toString(), Charsets.UTF_8)
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    /** 新建或更新笔记（id 为 null 时新建，返回保存后的笔记） */
    suspend fun saveNote(
        id: String? = null,
        title: String,
        content: String,
        source: String = "manual",
    ): LibraryNote = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val cleanTitle = title.trim().ifEmpty { defaultTitle(content, now) }
            val list = _notes.value
            val existing = id?.let { key -> list.firstOrNull { it.id == key } }
            val note = if (existing != null) {
                existing.copy(title = cleanTitle, content = content.trim(), updatedAt = now)
            } else {
                seq += 1
                LibraryNote(
                    id = "n${now}_${seq}",
                    title = cleanTitle,
                    content = content.trim(),
                    source = source,
                    createdAt = now,
                    updatedAt = now,
                )
            }
            val next = (list.filterNot { it.id == note.id } + note).sortedByDescending { it.updatedAt }
            _notes.value = next
            persistLocked(next)
            note
        }
    }

    suspend fun deleteNote(id: String) {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val list = _notes.value
                val next = list.filterNot { it.id == id }
                if (next.size != list.size) {
                    _notes.value = next
                    persistLocked(next)
                }
            }
        }
    }

    private fun defaultTitle(content: String, now: Long): String {
        val firstLine = content.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val short = firstLine.take(24)
        return if (short.isNotEmpty()) short else "笔记 ${java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(now))}"
    }
}