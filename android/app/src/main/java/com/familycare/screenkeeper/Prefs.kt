package com.familycare.screenkeeper

import android.content.Context
import java.util.UUID

/** Lightweight persistent config shared across the app's components. */
object Prefs {
    private const val NAME = "screenkeeper"

    private fun sp(context: Context) =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun serverUrl(context: Context): String =
        sp(context).getString("serverUrl", "")!!.trim()

    fun token(context: Context): String =
        sp(context).getString("token", "")!!

    fun deviceName(context: Context): String =
        sp(context).getString("deviceName", "")!!

    /** Stable per-install id, generated once on first access. */
    fun deviceId(context: Context): String {
        val existing = sp(context).getString("deviceId", null)
        if (existing != null) return existing
        val id = "and-" + UUID.randomUUID().toString().substring(0, 12)
        sp(context).edit().putString("deviceId", id).apply()
        return id
    }

    fun saveConfig(context: Context, serverUrl: String, token: String, deviceName: String) {
        sp(context).edit()
            .putString("serverUrl", serverUrl.trim())
            .putString("token", token)
            .putString("deviceName", deviceName)
            .apply()
    }

    fun setRunning(context: Context, value: Boolean) =
        sp(context).edit().putBoolean("running", value).apply()

    fun isRunning(context: Context): Boolean =
        sp(context).getBoolean("running", false)

    fun userStopped(context: Context): Boolean {
        val prefs = sp(context)
        if (prefs.contains("userStopped")) {
            return prefs.getBoolean("userStopped", false)
        }
        val value = isConfigured(context) && !isRunning(context)
        setUserStopped(context, value)
        return value
    }

    fun setUserStopped(context: Context, value: Boolean) =
        sp(context).edit().putBoolean("userStopped", value).apply()

    fun setSchedule(context: Context, dailyEnabled: Boolean, dailyTime: String?, onceAtMs: Long) {
        sp(context).edit()
            .putBoolean("dailyEnabled", dailyEnabled)
            .putString("dailyTime", dailyTime)
            .putLong("onceAtMs", onceAtMs)
            .apply()
    }

    fun setLockBehavior(context: Context, pauseMedia: Boolean, mute: Boolean) {
        sp(context).edit()
            .putBoolean("pauseMediaOnLock", pauseMedia)
            .putBoolean("muteOnLock", mute)
            .apply()
    }

    fun pauseMediaOnLock(context: Context): Boolean =
        sp(context).getBoolean("pauseMediaOnLock", true)

    fun muteOnLock(context: Context): Boolean =
        sp(context).getBoolean("muteOnLock", false)

    fun dailyEnabled(context: Context): Boolean =
        sp(context).getBoolean("dailyEnabled", false)

    fun dailyTime(context: Context): String? =
        sp(context).getString("dailyTime", null)

    fun onceAtMs(context: Context): Long =
        sp(context).getLong("onceAtMs", 0L)

    fun isConfigured(context: Context): Boolean =
        serverUrl(context).isNotEmpty() && token(context).isNotEmpty()

    fun wechatSender(context: Context): String =
        sp(context).getString("wechatSender", "")!!.trim()

    fun setWechatSender(context: Context, value: String) =
        sp(context).edit().putString("wechatSender", value.trim()).apply()
}
