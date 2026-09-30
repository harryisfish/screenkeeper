package com.familycare.screenkeeper

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.util.Calendar

/** Arms local alarms for daily and one-off screen-off, independent of polling. */
object ScheduleManager {
    private const val TAG = "ScheduleManager"
    const val EXTRA_KIND = "kind"
    const val KIND_DAILY = "daily"
    const val KIND_ONCE = "once"
    private const val REQ_DAILY = 1001
    private const val REQ_ONCE = 1002

    /** Persist and (re)arm alarms from the latest schedule the server sent. */
    fun apply(context: Context, dailyEnabled: Boolean, dailyTime: String?, onceAtMs: Long) {
        Prefs.setSchedule(context, dailyEnabled, dailyTime, onceAtMs)
        rearm(context)
    }

    /** Re-arm alarms from persisted schedule (used on boot and after firing). */
    fun rearm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val dailyPi = pendingIntent(context, REQ_DAILY, KIND_DAILY)
        val nextDaily = nextDailyTrigger(Prefs.dailyEnabled(context), Prefs.dailyTime(context))
        if (nextDaily != null) {
            scheduleExact(am, nextDaily, dailyPi)
            Log.i(TAG, "daily armed for $nextDaily")
        } else {
            am.cancel(dailyPi)
        }

        val oncePi = pendingIntent(context, REQ_ONCE, KIND_ONCE)
        val onceAt = Prefs.onceAtMs(context)
        if (onceAt > System.currentTimeMillis()) {
            scheduleExact(am, onceAt, oncePi)
            Log.i(TAG, "once armed for $onceAt")
        } else {
            am.cancel(oncePi)
        }
    }

    private fun nextDailyTrigger(enabled: Boolean, time: String?): Long? {
        if (!enabled || time == null) return null
        val parts = time.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!next.after(now)) next.add(Calendar.DAY_OF_YEAR, 1)
        return next.timeInMillis
    }

    private fun pendingIntent(context: Context, reqCode: Int, kind: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.familycare.screenkeeper.ALARM_$kind"
            putExtra(EXTRA_KIND, kind)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, reqCode, intent, flags)
    }

    private fun scheduleExact(am: AlarmManager, triggerAt: Long, pi: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                return
            }
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }
}
