package com.wordpalace.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.wordpalace.app.LeXueActivity
import com.wordpalace.app.R
import com.wordpalace.app.core.study.DailyLogic
import com.wordpalace.app.core.study.DailyRow
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** 桌面小组件快照：直接读 filesDir/study/daily.json 与 SharedPreferences("lexue_gamify") */
data class WidgetSnapshot(
    val streak: Int,
    val reviewed: Int,
    val learned: Int,
    val todayXp: Int,
    val totalXp: Int,
)

object WidgetData {
    fun read(context: Context): WidgetSnapshot {
        var streak = 0
        var reviewed = 0
        var learned = 0
        var todayXp = 0
        var totalXp = 0
        try {
            val today = LocalDate.now()
            val key = DailyLogic.dayKey(today)
            val map = HashMap<String, DailyRow>()
            val f = File(File(context.filesDir, "study"), "daily.json")
            if (f.exists()) {
                val arr = JSONObject(f.readText(Charsets.UTF_8)).optJSONArray("daily")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val d = o.optString("d", "")
                        if (d.isNotEmpty()) {
                            map[d] = DailyRow(d, o.optInt("reviewed", 0), o.optInt("learned", 0), o.optInt("correct", 0))
                        }
                    }
                }
            }
            val row = map[key]
            reviewed = row?.reviewed ?: 0
            learned = row?.learned ?: 0
            streak = DailyLogic.streak(map, today)

            val sp = context.getSharedPreferences("lexue_gamify", Context.MODE_PRIVATE)
            totalXp = sp.getInt("totalXp", 0)
            val days = sp.getString("xpDays", "") ?: ""
            if (days.isNotEmpty()) todayXp = JSONObject(days).optInt(key, 0)
        } catch (_: Exception) {
        }
        return WidgetSnapshot(streak, reviewed, learned, todayXp, totalXp)
    }
}

/** 桌面小组件（RemoteViews 实现，无额外依赖）：连续打卡 / 今日复习 / XP，点一下打开乐学 */
class LeXueWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateOne(context, appWidgetManager, id)
    }

    companion object {
        fun refresh(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(context, LeXueWidgetProvider::class.java))
                if (ids.isEmpty()) return
                for (id in ids) updateOne(context, manager, id)
            } catch (_: Exception) {
            }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, widgetId: Int) {
            try {
                val snap = WidgetData.read(context)
                val views = RemoteViews(context.packageName, R.layout.widget_lexue)
                views.setTextViewText(
                    R.id.widget_streak,
                    if (snap.streak > 0) "🔥 连续打卡 ${snap.streak} 天" else "🔥 今天开始打卡吧",
                )
                views.setTextViewText(
                    R.id.widget_stats,
                    if (snap.reviewed > 0 || snap.learned > 0) {
                        "今日复习 ${snap.reviewed} 次 · 新学 ${snap.learned} 词 · ${snap.todayXp} XP"
                    } else {
                        "累计 ${snap.totalXp} XP · 点我开始今天的学习"
                    },
                )
                val launch = Intent(context, LeXueActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pi = PendingIntent.getActivity(
                    context,
                    widgetId,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_root, pi)
                manager.updateAppWidget(widgetId, views)
            } catch (_: Exception) {
            }
        }
    }
}