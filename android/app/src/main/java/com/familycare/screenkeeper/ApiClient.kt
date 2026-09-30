package com.familycare.screenkeeper

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/** Result of a poll: commands to run now plus the current schedule config. */
data class PollResult(
    val pollIntervalSec: Int,
    val commands: List<Command>,
    val dailyEnabled: Boolean,
    val dailyTime: String?,
    val onceAtMs: Long,
    val pauseMediaOnLock: Boolean,
    val muteOnLock: Boolean,
)

data class Command(val type: String, val value: Int?)

/** Talks to the control server using the platform HTTP client (no extra deps). */
object ApiClient {
    private const val TAG = "ApiClient"

    fun poll(context: Context): PollResult? {
        val base = Prefs.serverUrl(context)
        val token = Prefs.token(context)
        if (base.isEmpty() || token.isEmpty()) return null

        val url = URL(base.trimEnd('/') + "/api/device/poll")
        val body = JSONObject().apply {
            put("deviceId", Prefs.deviceId(context))
            put("name", Prefs.deviceName(context))
            put("status", JSONObject().apply {
                batteryLevel(context)?.let { put("battery", it) }
                LockController.currentBrightnessPercent(context)?.let { put("brightness", it) }
                put("androidVersion", Build.VERSION.RELEASE)
            })
        }.toString()

        var conn: HttpURLConnection? = null
        return try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-control-token", token)
            }
            conn.outputStream.use { it.write(body.toByteArray()) }

            val code = conn.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "poll http $code")
                return null
            }
            val text = conn.inputStream.bufferedReader().use(BufferedReader::readText)
            parse(text)
        } catch (e: Exception) {
            Log.w(TAG, "poll failed: ${e.message}")
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun parse(text: String): PollResult {
        val json = JSONObject(text)
        val config = json.optJSONObject("config")
        val interval = config?.optInt("pollIntervalSec", 5) ?: 5

        val cmds = mutableListOf<Command>()
        json.optJSONArray("commands")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                val value = if (c.has("value") && !c.isNull("value")) c.getInt("value") else null
                cmds.add(Command(c.getString("type"), value))
            }
        }

        val schedule = json.optJSONObject("schedule")
        val dailyEnabled = schedule?.optBoolean("dailyEnabled", false) ?: false
        val dailyTime =
            if (schedule != null && !schedule.isNull("dailyTime"))
                schedule.optString("dailyTime", "").ifEmpty { null }
            else null
        val onceAtMs =
            if (schedule != null && !schedule.isNull("onceAtMs"))
                schedule.optLong("onceAtMs", 0L)
            else 0L

        val settings = json.optJSONObject("settings")
        val pauseMedia = settings?.optBoolean("pauseMediaOnLock", true) ?: true
        val mute = settings?.optBoolean("muteOnLock", false) ?: false

        return PollResult(interval, cmds, dailyEnabled, dailyTime, onceAtMs, pauseMedia, mute)
    }

    private fun batteryLevel(context: Context): Int? {
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (level in 0..100) level else null
        } catch (e: Exception) {
            null
        }
    }
}
