package com.wordpalace.app.core.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Calendar

/** 每日学习提醒设置 */
data class ReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = 20,
    val minute: Int = 0,
)

/**
 * 学习提醒（本地通知）：SharedPreferences("lexue_reminder") + AlarmManager 每日重复。
 * 使用 setInexactRepeating，不需要 Android 12+ 的精确闹钟权限；设备重启后由 ReminderReceiver 重新排期。
 */
object ReminderStore {
    private const val PREFS = "lexue_reminder"
    private const val K_ENABLED = "enabled"
    private const val K_HOUR = "hour"
    private const val K_MINUTE = "minute"
    private const val REQUEST_CODE = 1001

    private var appContext: Context? = null
    private val _settings = MutableStateFlow(ReminderSettings())
    val settings: StateFlow<ReminderSettings> = _settings

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        _settings.value = read()
    }

    private fun read(): ReminderSettings {
        val sp = prefs() ?: return ReminderSettings()
        return ReminderSettings(
            enabled = sp.getBoolean(K_ENABLED, false),
            hour = sp.getInt(K_HOUR, 20).coerceIn(0, 23),
            minute = sp.getInt(K_MINUTE, 0).coerceIn(0, 59),
        )
    }

    /** 保存设置并立即生效（排期或取消闹钟） */
    fun update(context: Context, settings: ReminderSettings) {
        if (appContext == null) init(context)
        val clean = settings.copy(
            hour = settings.hour.coerceIn(0, 23),
            minute = settings.minute.coerceIn(0, 59),
        )
        _settings.value = clean
        prefs()?.edit()
            ?.putBoolean(K_ENABLED, clean.enabled)
            ?.putInt(K_HOUR, clean.hour)
            ?.putInt(K_MINUTE, clean.minute)
            ?.apply()
        apply(context.applicationContext)
    }

    fun apply(context: Context) {
        if (_settings.value.enabled) schedule(context) else cancel(context)
    }

    private fun pendingIntent(context: Context, flags: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_REMIND)
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(context: Context) {
        try {
            val s = _settings.value
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = pendingIntent(context, PendingIntent.FLAG_UPDATE_CURRENT)
            am.cancel(pi)
            val now = Calendar.getInstance()
            val next = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, s.hour)
                set(Calendar.MINUTE, s.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
            }
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                next.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi,
            )
        } catch (_: Exception) {
        }
    }

    fun cancel(context: Context) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = pendingIntent(context, PendingIntent.FLAG_NO_CREATE) ?: return
            am.cancel(pi)
            pi.cancel()
        } catch (_: Exception) {
        }
    }
}