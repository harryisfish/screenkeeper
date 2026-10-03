package com.familycare.screenkeeper

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/** Optional China-friendly trigger for an explicit WeChat notification command. */
class WeChatNotificationService : NotificationListenerService() {
    private var lastTriggerMs = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != WECHAT_PACKAGE) return
        val extras = sbn.notification.extras
        val text = listOf(
            extras.getCharSequence("android.title"),
            extras.getCharSequence("android.text"),
            extras.getCharSequence("android.bigText"),
        ).filterNotNull().joinToString(" ")
        if (!text.contains("SCREEN_OFF", ignoreCase = true) && !text.contains("息屏管家:息屏")) return
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < COOLDOWN_MS) return
        lastTriggerMs = now
        Log.i(TAG, "accepted WeChat screen-off notification")
        LockController.performScreenOff(this)
    }

    companion object {
        private const val TAG = "WeChatNotification"
        private const val WECHAT_PACKAGE = "com.tencent.mm"
        private const val COOLDOWN_MS = 10_000L
    }
}
