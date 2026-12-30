package com.wordpalace.app.core.gamify

import android.content.Context
import android.content.SharedPreferences
import com.wordpalace.app.core.study.DailyLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.time.LocalDate

/**
 * 打卡积分本地仓库：SharedPreferences("lexue_gamify")。
 * - totalXp / goalXp / xpDays（JSON 对象：YYYY-MM-DD → 当日 XP）
 * - 桌面小组件（LeXueWidgetProvider）直接读同一份 SharedPreferences
 */
object GamifyStore {
    private const val PREFS_NAME = "lexue_gamify"
    private const val K_TOTAL = "totalXp"
    private const val K_GOAL = "goalXp"
    private const val K_DAYS = "xpDays"

    private var appContext: Context? = null
    private val lock = Any()

    private val _state = MutableStateFlow(GamifyState())
    val state: StateFlow<GamifyState> = _state

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (appContext != null) return
        synchronized(lock) {
            if (appContext != null) return
            appContext = context.applicationContext
            _state.value = read()
        }
    }

    private fun read(): GamifyState {
        val sp = prefs() ?: return GamifyState()
        val total = sp.getInt(K_TOTAL, 0).coerceAtLeast(0)
        val goal = sp.getInt(K_GOAL, GamifyState.DEFAULT_GOAL_XP)
            .coerceIn(GamifyState.MIN_GOAL_XP, GamifyState.MAX_GOAL_XP)
        val map = HashMap<String, Int>()
        try {
            val raw = sp.getString(K_DAYS, "") ?: ""
            if (raw.isNotEmpty()) {
                val o = JSONObject(raw)
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = o.optInt(k, 0)
                    if (v > 0) map[k] = v
                }
            }
        } catch (_: Exception) {
        }
        return GamifyState(totalXp = total, xpByDay = map, goalXp = goal)
    }

    private fun persist(s: GamifyState) {
        val sp = prefs() ?: return
        val o = JSONObject()
        for ((k, v) in s.xpByDay) o.put(k, v)
        sp.edit()
            .putInt(K_TOTAL, s.totalXp)
            .putInt(K_GOAL, s.goalXp)
            .putString(K_DAYS, o.toString())
            .apply()
    }

    /** 加 XP（线程安全）；返回加完后的总 XP */
    fun addXp(amount: Int, dayKey: String = DailyLogic.dayKey()): Int {
        if (amount <= 0) return _state.value.totalXp
        synchronized(lock) {
            var next = GamifyLogic.addXp(_state.value, amount, dayKey)
            // 轻度清理：只保留按日期倒序最近的 120 天
            if (next.xpByDay.size > 150) {
                val today = LocalDate.now()
                val keys = next.xpByDay.keys.sortedDescending()
                next = GamifyLogic.prune(next, keys, 120)
            }
            _state.value = next
            persist(next)
            return next.totalXp
        }
    }

    /** 答题评分 → XP（0 忘记 / 1 模糊 / 2 记得 / 3 太简单） */
    fun awardForGrade(grade: Int, dayKey: String = DailyLogic.dayKey()): Int =
        addXp(GamifyLogic.xpForGrade(grade), dayKey)

    fun reload() {
        synchronized(lock) { _state.value = read() }
    }

    fun setGoal(goal: Int) {
        synchronized(lock) {
            val next = _state.value.copy(
                goalXp = goal.coerceIn(GamifyState.MIN_GOAL_XP, GamifyState.MAX_GOAL_XP)
            )
            _state.value = next
            persist(next)
        }
    }
}