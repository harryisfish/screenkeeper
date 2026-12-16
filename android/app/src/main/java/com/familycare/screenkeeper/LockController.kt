package com.familycare.screenkeeper

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent

/** Executes the two device actions: lock (screen off) and brightness. */
object LockController {
    private const val TAG = "LockController"

    fun adminComponent(context: Context) =
        ComponentName(context, ScreenAdminReceiver::class.java)

    private fun dpm(context: Context) =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    fun isAdminActive(context: Context): Boolean =
        dpm(context).isAdminActive(adminComponent(context))

    fun canWriteSettings(context: Context): Boolean =
        Settings.System.canWrite(context)

    /** Turn the screen off / lock the device now. */
    fun lockNow(context: Context): Boolean {
        return try {
            if (isAdminActive(context)) {
                dpm(context).lockNow()
                true
            } else {
                Log.w(TAG, "lockNow ignored: device admin not active")
                false
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "lockNow failed", e)
            false
        }
    }

    /**
     * Full screen-off action used for both remote and scheduled locks: applies
     * the per-device behavior (pause media / mute) and then locks the screen.
     */
    fun performScreenOff(context: Context): Boolean {
        if (!isAdminActive(context)) {
            Log.w(TAG, "performScreenOff ignored: device admin not active")
            return false
        }
        if (Prefs.pauseMediaOnLock(context)) pauseMedia(context)
        if (Prefs.muteOnLock(context)) muteMedia(context)
        return lockNow(context)
    }

    private fun audioManager(context: Context) =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** Ask the currently active media session (video/music) to pause. */
    fun pauseMedia(context: Context) {
        try {
            val am = audioManager(context)
            val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
            val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
            am.dispatchMediaKeyEvent(down)
            am.dispatchMediaKeyEvent(up)
        } catch (e: Exception) {
            Log.w(TAG, "pauseMedia failed: ${e.message}")
        }
    }

    /** Mute the media (music) stream. */
    fun muteMedia(context: Context) {
        try {
            audioManager(context).adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_MUTE,
                0,
            )
        } catch (e: Exception) {
            Log.w(TAG, "muteMedia failed: ${e.message}")
        }
    }

    /**
     * Set the system screen brightness. [percent] is 0-100. Switches to manual
     * brightness mode so the value takes effect on the currently lit screen.
     */
    fun setBrightnessPercent(context: Context, percent: Int): Boolean {
        if (!canWriteSettings(context)) {
            Log.w(TAG, "brightness ignored: no WRITE_SETTINGS permission")
            return false
        }
        val clamped = percent.coerceIn(0, 100)
        val value = (clamped / 100f * 255f).toInt().coerceIn(1, 255)
        return try {
            val cr = context.contentResolver
            Settings.System.putInt(
                cr,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, value)
            true
        } catch (e: Exception) {
            Log.e(TAG, "setBrightness failed", e)
            false
        }
    }

    fun currentBrightnessPercent(context: Context): Int? {
        return try {
            val raw = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
            )
            (raw / 255f * 100f).toInt().coerceIn(0, 100)
        } catch (e: Exception) {
            null
        }
    }
}
