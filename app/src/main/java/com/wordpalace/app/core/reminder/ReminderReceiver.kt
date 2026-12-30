package com.wordpalace.app.core.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.wordpalace.app.LeXueActivity
import com.wordpalace.app.R
import com.wordpalace.app.core.study.DailyLogic
import com.wordpalace.app.core.study.DailyRow
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** 每日学习提醒的广播接收器：发通知 + 设备重启后重新排期 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        ReminderStore.init(context)
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                if (ReminderStore.settings.value.enabled) ReminderStore.schedule(context)
            }
            ACTION_REMIND -> {
                if (!ReminderStore.settings.value.enabled) return
                notifyReminder(context)
                // 保险起见再排一次（setInexactRepeating 已能每日重复）
                ReminderStore.schedule(context)
            }
        }
    }

    private fun notifyReminder(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "学习提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "每日学习打卡提醒"
                    }
                )
            }
            val launch = Intent(context, LeXueActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context, NOTIFY_ID, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val text = buildText(context)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("乐学 · 该学习啦")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            nm.notify(NOTIFY_ID, notification)
        } catch (_: Exception) {
        }
    }

    /** 从 daily.json 读今天进度与连续打卡，生成一句鼓励文案 */
    private fun buildText(context: Context): String {
        return try {
            val f = File(File(context.filesDir, "study"), "daily.json")
            val map = HashMap<String, DailyRow>()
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
            val today = map[DailyLogic.dayKey(LocalDate.now())]
            val reviewed = today?.reviewed ?: 0
            val streak = DailyLogic.streak(map, LocalDate.now())
            when {
                reviewed > 0 && streak > 0 -> "今天已复习 $reviewed 次，连续打卡 $streak 天，继续保持！"
                streak > 0 -> "昨天已打卡 $streak 天，今天花 5 分钟背几个单词吧。"
                else -> "每天一点，词库自然长大。打开乐学完成今天的单词目标吧。"
            }
        } catch (_: Exception) {
            "每天一点，词库自然长大。打开乐学完成今天的单词目标吧。"
        }
    }

    companion object {
        const val ACTION_REMIND = "com.wordpalace.app.action.REMIND"
        const val CHANNEL_ID = "lexue_reminder"
        const val NOTIFY_ID = 2001
    }
}