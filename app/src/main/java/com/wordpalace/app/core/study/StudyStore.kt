package com.wordpalace.app.core.study

import android.content.Context
import android.content.SharedPreferences
import com.wordpalace.app.core.gamify.GamifyStore
import com.wordpalace.app.widget.LeXueWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 学习域本地仓库（2.0 原生版）：
 * - 数据文件：filesDir/study/cards.json、daily.json（原子写；不再依赖 WebView IndexedDB）
 * - 设置：SharedPreferences("lexue_study")，默认值与旧版 DEFAULT_SETTINGS 对齐
 * - 首次启动可用 [importLegacyJson] 吃进 1.x 旧版的 cards / daily / wp.settings（只读旧数据，不删不改）
 */
object StudyStore {
    private const val PREFS_NAME = "lexue_study"
    private const val K_BOOK = "bookId"
    private const val K_DAILY_NEW = "dailyNew"
    private const val K_DAILY_LIMIT = "dailyLimit"
    private const val K_AUTO_SPEAK = "autoSpeak"
    private const val FILE_CARDS = "cards.json"
    private const val FILE_DAILY = "daily.json"

    private lateinit var appContext: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    private val _cards = MutableStateFlow<List<Card>>(emptyList())
    val cards: StateFlow<List<Card>> = _cards

    private val _daily = MutableStateFlow<Map<String, DailyRow>>(emptyMap())
    val daily: StateFlow<Map<String, DailyRow>> = _daily

    private val _settings = MutableStateFlow(StudySettings())
    val settings: StateFlow<StudySettings> = _settings

    private val _books = MutableStateFlow<List<BookInfo>>(emptyList())
    val books: StateFlow<List<BookInfo>> = _books

    /** 词库 + 词书加载完成（首页/学习页据此显示真实数据而不是空状态） */
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    @Volatile
    var bank: WordBank? = null
        private set

    private fun prefs(): SharedPreferences? =
        if (::appContext.isInitialized) appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) else null

    /** 幂等初始化：读设置 → 读卡片/每日统计 → 后台加载 2MB 离线词库与词书 */
    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        _settings.value = readSettings()
        scope.launch {
            try {
                val loadedCards = loadCardsFromDisk()
                val loadedDaily = loadDailyFromDisk()
                synchronized(lock) {
                    _cards.value = loadedCards
                    _daily.value = loadedDaily
                }
                bank = WordBank.load(appContext)
                _books.value = WordBank.loadBooks(appContext)
            } catch (_: Throwable) {
                // 词库异常时保持 ready=false，页面显示加载/出错提示，不崩溃
            } finally {
                _ready.value = true
            }
        }
    }

    /** 2.5：备份恢复后从磁盘重新加载（卡片 / 每日统计 / 设置） */
    fun reloadFromDisk() {
        try {
            val c = loadCardsFromDisk()
            val d = loadDailyFromDisk()
            synchronized(lock) {
                _cards.value = c
                _daily.value = d
                _settings.value = readSettings()
            }
            try {
                LeXueWidgetProvider.refresh(appContext)
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    // ------------------------------------------------------------------ 设置

    private fun readSettings(): StudySettings {
        val sp = prefs() ?: return StudySettings()
        return StudySettings(
            bookId = sp.getString(K_BOOK, "cet4") ?: "cet4",
            dailyNew = sp.getInt(K_DAILY_NEW, 20),
            dailyLimit = sp.getInt(K_DAILY_LIMIT, 120),
            autoSpeak = sp.getBoolean(K_AUTO_SPEAK, true),
        )
    }

    private fun writeSettingsLocked(s: StudySettings) {
        prefs()?.edit()?.apply {
            putString(K_BOOK, s.bookId)
            putInt(K_DAILY_NEW, s.dailyNew)
            putInt(K_DAILY_LIMIT, s.dailyLimit)
            putBoolean(K_AUTO_SPEAK, s.autoSpeak)
        }?.apply()
    }

    suspend fun updateSettings(transform: (StudySettings) -> StudySettings) {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val next = transform(_settings.value)
                _settings.value = next
                writeSettingsLocked(next)
            }
        }
    }

    suspend fun setBookId(bookId: String) = updateSettings { it.copy(bookId = bookId) }
    suspend fun setDailyNew(n: Int) = updateSettings { it.copy(dailyNew = n.coerceIn(1, 500)) }
    suspend fun setDailyLimit(n: Int) = updateSettings { it.copy(dailyLimit = n.coerceIn(1, 2000)) }
    suspend fun setAutoSpeak(enabled: Boolean) = updateSettings { it.copy(autoSpeak = enabled) }

    // ------------------------------------------------------------------ 队列 / 复习

    private fun dueCardsLocked(now: Long): List<Card> =
        _cards.value.filter { it.due <= now }.sortedBy { it.due }

    private fun newCardsLocked(limit: Int): List<Card> =
        _cards.value.filter { it.state == STATE_NEW }.sortedBy { it.createdAt }.take(limit)

    /** 复习队列：到期卡 + 到期<12 张时补新卡，按 dailyLimit 截断（对齐 view-review.js buildQueue） */
    fun buildReviewQueue(now: Long = System.currentTimeMillis()): List<Card> {
        synchronized(lock) {
            val s = _settings.value
            val due = dueCardsLocked(now)
            val out = ArrayList<Card>()
            val seen = HashSet<String>()
            for (c in due) if (seen.add(c.id)) out.add(c)
            if (due.size < 12) {
                for (c in newCardsLocked(minOf(s.dailyNew, 30))) if (seen.add(c.id)) out.add(c)
            }
            return out.take(s.dailyLimit)
        }
    }

    /** 学新词：从当前词书取未建卡的词，按 dailyNew 建卡并返回（对齐 view-review.js startNew） */
    suspend fun startNewWords(now: Long = System.currentTimeMillis()): List<Card> = withContext(Dispatchers.IO) {
        val b = bank ?: return@withContext emptyList()
        synchronized(lock) {
            val s = _settings.value
            val existing = _cards.value.mapTo(HashSet()) { it.id }
            val picked = ArrayList<WordEntry>()
            for (e in b.bookEntries(s.bookId)) {
                if (picked.size >= s.dailyNew) break
                if (e.word.lowercase() in existing) continue
                picked.add(e)
            }
            if (picked.isEmpty()) {
                emptyList()
            } else {
                val created = ArrayList<Card>(picked.size)
                picked.forEachIndexed { i, e ->
                    created.add(
                        Card(
                            id = e.word.lowercase(),
                            word = e.word,
                            phonetic = e.phonetic,
                            trans = e.trans,
                            source = "book",
                            bookId = s.bookId,
                            ease = 2.5,
                            interval = 0,
                            reps = 0,
                            lapses = 0,
                            state = STATE_NEW,
                            due = now,
                            lastReview = 0L,
                            createdAt = now + i,
                        )
                    )
                }
                _cards.value = _cards.value + created
                persistCardsLocked()
                created
            }
        }
    }

    /** 一次评分：更新卡片 + 当日统计（reviewed+1；新卡再加 learned+1），返回更新后的卡 */
    suspend fun recordAnswer(cardId: String, grade: Int, now: Long = System.currentTimeMillis()): Card? =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val list = _cards.value
                val idx = list.indexOfFirst { it.id == cardId }
                if (idx < 0) {
                    null
                } else {
                    val old = list[idx]
                    val wasNew = old.state == STATE_NEW
                    val updated = Sm2.applyReview(old, grade, now)
                    _cards.value = list.toMutableList().also { it[idx] = updated }
                    bumpDailyLocked("reviewed", 1)
                    if (wasNew) bumpDailyLocked("learned", 1)
                    persistCardsLocked()
                    persistDailyLocked()
                    // 2.1：答题给 XP（打卡积分），并顺便刷新桌面小组件
                    try {
                        GamifyStore.awardForGrade(grade, DailyLogic.dayKey())
                        LeXueWidgetProvider.refresh(appContext)
                    } catch (_: Exception) {
                    }
                    updated
                }
            }
        }

    private fun bumpDailyLocked(field: String, n: Int) {
        val key = DailyLogic.dayKey()
        val map = _daily.value.toMutableMap()
        val row = map[key] ?: DailyRow(key)
        map[key] = when (field) {
            "reviewed" -> row.copy(reviewed = row.reviewed + n)
            "learned" -> row.copy(learned = row.learned + n)
            else -> row.copy(correct = row.correct + n)
        }
        _daily.value = map
    }

    // ------------------------------------------------------------------ 生词本

    /** 词典/生词本加词（对齐 UIKit.addWord）：已存在只补 trans/phonetic，不动调度字段 */
    suspend fun addWord(
        word: String,
        source: String = "manual",
        trans: String = "",
        phonetic: String = "",
    ): Card? = withContext(Dispatchers.IO) {
        val w = word.trim()
        if (w.isEmpty()) return@withContext null
        val id = w.lowercase()
        synchronized(lock) {
            val e = bank?.lemma(w) ?: bank?.lookup(w)
            val list = _cards.value
            val existing = list.firstOrNull { it.id == id }
            if (existing != null) {
                val newTrans = trans.ifEmpty { e?.trans ?: "" }
                val newPhonetic = phonetic.ifEmpty { e?.phonetic ?: "" }
                val merged = existing.copy(
                    trans = newTrans.ifEmpty { existing.trans },
                    phonetic = newPhonetic.ifEmpty { existing.phonetic },
                )
                if (merged != existing) {
                    _cards.value = list.map { if (it.id == id) merged else it }
                    persistCardsLocked()
                }
                merged
            } else {
                val now = System.currentTimeMillis()
                val c = Card(
                    id = id,
                    word = w,
                    phonetic = phonetic.ifEmpty { e?.phonetic ?: "" },
                    trans = trans.ifEmpty { e?.trans ?: "" },
                    source = source,
                    bookId = _settings.value.bookId,
                    ease = 2.5,
                    interval = 0,
                    reps = 0,
                    lapses = 0,
                    state = STATE_NEW,
                    due = now,
                    lastReview = 0L,
                    createdAt = now,
                )
                _cards.value = list + c
                persistCardsLocked()
                c
            }
        }
    }

    suspend fun deleteCard(id: String) {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val list = _cards.value
                val next = list.filterNot { it.id == id }
                if (next.size != list.size) {
                    _cards.value = next
                    persistCardsLocked()
                }
            }
        }
    }

    /** 2.1：保存单词笔记（语音转文字 / 手写），空笔记即清空 */
    suspend fun updateCardNote(cardId: String, note: String): Card? = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val list = _cards.value
            val idx = list.indexOfFirst { it.id == cardId }
            if (idx < 0) {
                null
            } else {
                val updated = list[idx].copy(note = note.trim())
                _cards.value = list.toMutableList().also { it[idx] = updated }
                persistCardsLocked()
                updated
            }
        }
    }

    // ------------------------------------------------------------------ 旧版数据迁移

    /**
     * 吃进旧版 1.x 的数据（WebView 里 IndexedDB 的 cards / daily + localStorage wp.settings）。
     * 只在本地对应数据为空时写入；旧数据源本身原样保留。
     */
    fun importLegacyJson(json: String) {
        scope.launch {
            try {
                val root = JSONObject(json)
                val cardsArr = root.optJSONArray("cards")
                val dailyArr = root.optJSONArray("daily")
                val settingsObj = root.optJSONObject("settings")
                synchronized(lock) {
                    if (_cards.value.isEmpty() && cardsArr != null && cardsArr.length() > 0) {
                        val list = ArrayList<Card>(cardsArr.length())
                        val seen = HashSet<String>()
                        for (i in 0 until cardsArr.length()) {
                            try {
                                val c = cardFromJson(cardsArr.getJSONObject(i))
                                if (c.id.isNotEmpty() && seen.add(c.id)) list.add(c)
                            } catch (_: Exception) {
                            }
                        }
                        if (list.isNotEmpty()) {
                            _cards.value = list
                            persistCardsLocked()
                        }
                    }
                    if (_daily.value.isEmpty() && dailyArr != null && dailyArr.length() > 0) {
                        val map = HashMap<String, DailyRow>()
                        for (i in 0 until dailyArr.length()) {
                            try {
                                val o = dailyArr.getJSONObject(i)
                                val d = o.optString("d", "")
                                if (d.isNotEmpty()) {
                                    map[d] = DailyRow(
                                        d = d,
                                        reviewed = o.optInt("reviewed", 0),
                                        learned = o.optInt("learned", 0),
                                        correct = o.optInt("correct", 0),
                                    )
                                }
                            } catch (_: Exception) {
                            }
                        }
                        if (map.isNotEmpty()) {
                            _daily.value = map
                            persistDailyLocked()
                        }
                    }
                    if (settingsObj != null) {
                        val cur = _settings.value
                        val next = cur.copy(
                            bookId = settingsObj.optString("bookId", "").ifEmpty { cur.bookId },
                            dailyNew = settingsObj.optInt("dailyNew", cur.dailyNew).coerceIn(1, 500),
                            dailyLimit = settingsObj.optInt("dailyLimit", cur.dailyLimit).coerceIn(1, 2000),
                            autoSpeak = settingsObj.optBoolean("autoSpeak", cur.autoSpeak),
                        )
                        _settings.value = next
                        writeSettingsLocked(next)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    // ------------------------------------------------------------------ 磁盘读写

    private fun studyDir(): File = File(appContext.filesDir, "study").apply { if (!exists()) mkdirs() }

    private fun writeAtomic(file: File, text: String) {
        try {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(text, Charsets.UTF_8)
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                file.writeText(text, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun persistCardsLocked() {
        try {
            val arr = JSONArray()
            for (c in _cards.value) arr.put(cardToJson(c))
            writeAtomic(File(studyDir(), FILE_CARDS), JSONObject().put("v", 1).put("cards", arr).toString())
        } catch (_: Exception) {
        }
    }

    private fun persistDailyLocked() {
        try {
            val arr = JSONArray()
            for (row in _daily.value.values) {
                arr.put(
                    JSONObject()
                        .put("d", row.d)
                        .put("reviewed", row.reviewed)
                        .put("learned", row.learned)
                        .put("correct", row.correct)
                )
            }
            writeAtomic(File(studyDir(), FILE_DAILY), JSONObject().put("v", 1).put("daily", arr).toString())
        } catch (_: Exception) {
        }
    }

    private fun loadCardsFromDisk(): List<Card> {
        val f = File(studyDir(), FILE_CARDS)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONObject(f.readText(Charsets.UTF_8)).optJSONArray("cards") ?: return emptyList()
            val out = ArrayList<Card>(arr.length())
            for (i in 0 until arr.length()) {
                try {
                    out.add(cardFromJson(arr.getJSONObject(i)))
                } catch (_: Exception) {
                }
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadDailyFromDisk(): Map<String, DailyRow> {
        val f = File(studyDir(), FILE_DAILY)
        if (!f.exists()) return emptyMap()
        return try {
            val arr = JSONObject(f.readText(Charsets.UTF_8)).optJSONArray("daily") ?: return emptyMap()
            val map = HashMap<String, DailyRow>()
            for (i in 0 until arr.length()) {
                try {
                    val o = arr.getJSONObject(i)
                    val d = o.optString("d", "")
                    if (d.isNotEmpty()) {
                        map[d] = DailyRow(d, o.optInt("reviewed", 0), o.optInt("learned", 0), o.optInt("correct", 0))
                    }
                } catch (_: Exception) {
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun cardToJson(c: Card): JSONObject = JSONObject()
        .put("id", c.id)
        .put("word", c.word)
        .put("phonetic", c.phonetic)
        .put("trans", c.trans)
        .put("note", c.note)
        .put("source", c.source)
        .put("bookId", c.bookId)
        .put("imageIds", JSONArray(c.imageIds))
        .put("palaceId", c.palaceId)
        .put("ease", c.ease)
        .put("interval", c.interval)
        .put("reps", c.reps)
        .put("lapses", c.lapses)
        .put("state", c.state)
        .put("due", c.due)
        .put("lastReview", c.lastReview)
        .put("createdAt", c.createdAt)

    private fun cardFromJson(o: JSONObject): Card {
        val word = o.optString("word", "").ifEmpty { o.optString("id", "") }
        val id = o.optString("id", "").ifEmpty { word.lowercase() }
        val imageIds = ArrayList<String>()
        o.optJSONArray("imageIds")?.let { a -> for (i in 0 until a.length()) imageIds.add(a.optString(i)) }
        val ease = o.optDouble("ease", 2.5)
        return Card(
            id = id,
            word = word,
            phonetic = o.optString("phonetic", ""),
            trans = o.optString("trans", ""),
            note = o.optString("note", ""),
            source = o.optString("source", "manual"),
            bookId = o.optString("bookId", ""),
            imageIds = imageIds,
            palaceId = o.optString("palaceId", ""),
            ease = if (ease.isNaN()) 2.5 else ease,
            interval = o.optInt("interval", 0),
            reps = o.optInt("reps", 0),
            lapses = o.optInt("lapses", 0),
            state = o.optString("state", STATE_NEW),
            due = o.optLong("due", 0L),
            lastReview = o.optLong("lastReview", 0L),
            createdAt = o.optLong("createdAt", 0L),
        )
    }
}
