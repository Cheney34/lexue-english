package com.wordpalace.app.core.backup

import android.content.Context
import android.net.Uri
import com.wordpalace.app.core.gamify.GamifyStore
import com.wordpalace.app.core.library.LibraryStore
import com.wordpalace.app.core.reading.ReadingStore
import com.wordpalace.app.core.mistake.MistakeStore
import com.wordpalace.app.core.study.PathStore
import com.wordpalace.app.core.study.StudyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * 本地 / WebDAV 备份（2.5）：
 * - 备份内容：学习数据（cards.json、daily.json）、个人文库（library/notes.json）、阅读状态（reading/state.json）、
 *   以及 SharedPreferences：lexue_study / lexue_gamify / lexue_tts / lexue_stt / lexue_sound / lexue_reminder
 * - 明确不备份：lexue_ai（AI API Key）、lexue_stt 里不含密钥、模型文件、离线内容
 * - 恢复：校验 schema → 逐文件校验 JSON 并原子写入 → 恢复 SharedPreferences → 重载各 Store
 */
object BackupManager {
    private const val SCHEMA = 1
    private const val APP_TAG = "lexue"

    private val FILE_MAP = linkedMapOf(
        "study_cards" to "study/cards.json",
        "study_daily" to "study/daily.json",
        "library_notes" to "library/notes.json",
        "reading_state" to "reading/state.json",
        "mistakes" to "mistakes/items.json",
    )

    private val PREF_NAMES = listOf(
        "lexue_study", "lexue_gamify", "lexue_tts", "lexue_stt", "lexue_sound", "lexue_reminder", "lexue_path",
    )

    fun buildJson(context: Context): String {
        val app = context.applicationContext
        val root = JSONObject()
            .put("app", APP_TAG)
            .put("schema", SCHEMA)
            .put("exportedAt", System.currentTimeMillis())
        val files = JSONObject()
        for ((key, rel) in FILE_MAP) {
            val f = File(app.filesDir, rel)
            if (f.exists()) {
                try {
                    files.put(key, f.readText(Charsets.UTF_8))
                } catch (_: Exception) {
                }
            }
        }
        root.put("files", files)
        val prefs = JSONObject()
        for (name in PREF_NAMES) {
            val sp = app.getSharedPreferences(name, Context.MODE_PRIVATE)
            val o = JSONObject()
            for ((k, v) in sp.all) {
                if (v != null) o.put(k, v)
            }
            if (o.length() > 0) prefs.put(name, o)
        }
        root.put("prefs", prefs)
        return root.toString(2)
    }

    suspend fun restore(context: Context, json: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val app = context.applicationContext
            val root = JSONObject(json)
            if (root.optString("app") != APP_TAG) return@withContext Result.failure(IllegalStateException("不是乐学的备份文件"))
            val schema = root.optInt("schema", 0)
            if (schema <= 0 || schema > SCHEMA) return@withContext Result.failure(IllegalStateException("备份版本不兼容（schema=$schema）"))

            val files = root.optJSONObject("files") ?: JSONObject()
            for ((key, rel) in FILE_MAP) {
                val text = files.optString(key, "")
                if (text.isBlank()) continue
                // 每个文件必须是合法 JSON 对象，否则拒绝恢复
                try {
                    JSONObject(text)
                } catch (_: Exception) {
                    return@withContext Result.failure(IllegalStateException("备份中的 $key 数据损坏，已取消恢复"))
                }
                val target = File(app.filesDir, rel)
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, target.name + ".restore")
                tmp.writeText(text, Charsets.UTF_8)
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    target.writeText(text, Charsets.UTF_8)
                    tmp.delete()
                }
            }

            val prefs = root.optJSONObject("prefs")
            if (prefs != null) {
                for (name in prefs.keys()) {
                    if (name == "lexue_ai") continue
                    val o = prefs.optJSONObject(name) ?: continue
                    val sp = app.getSharedPreferences(name, Context.MODE_PRIVATE)
                    val ed = sp.edit()
                    ed.clear()
                    val ks = o.keys()
                    while (ks.hasNext()) {
                        val k = ks.next()
                        when (val v = o.opt(k)) {
                            is Boolean -> ed.putBoolean(k, v)
                            is Int -> ed.putInt(k, v)
                            is Long -> ed.putLong(k, v)
                            is Double -> ed.putFloat(k, v.toFloat())
                            is String -> ed.putString(k, v)
                        }
                    }
                    ed.apply()
                }
            }

            // 重载内存状态
            StudyStore.reloadFromDisk()
            GamifyStore.reload()
            LibraryStore.reload()
            ReadingStore.reload()
            PathStore.reload()
            MistakeStore.reload()
            Result.success(
                "恢复完成：${StudyStore.cards.value.size} 张单词卡、${LibraryStore.notes.value.size} 篇笔记、${ReadingStore.readIds.value.size} 篇已读短文"
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("备份解析失败：${e.message?.take(80) ?: "格式错误"}"))
        }
    }

    suspend fun exportToUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val json = buildJson(context)
            val out = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("无法写入所选位置"))
            out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            Result.success("已导出备份（${StudyStore.cards.value.size} 张单词卡、${LibraryStore.notes.value.size} 篇笔记）")
        } catch (e: Exception) {
            Result.failure(IllegalStateException("导出失败：${e.message?.take(60) ?: "未知错误"}"))
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: return@withContext Result.failure(IllegalStateException("无法读取所选文件"))
            restore(context, text)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("读取备份失败：${e.message?.take(60) ?: "未知错误"}"))
        }
    }
}