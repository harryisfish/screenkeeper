package com.familycare.screenkeeper

import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/** Optional China-friendly trigger for an explicit WeChat notification command. */
class WeChatNotificationService : NotificationListenerService() {
    private var lastTriggerMs = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != WECHAT_PACKAGE) return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()
        val text = listOf(
            title,
            extras.getCharSequence("android.text"),
            extras.getCharSequence("android.bigText"),
        ).filterNotNull().joinToString(" ")
        if (!matches(title, text, Prefs.wechatSender(this))) return
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < COOLDOWN_MS) return
        lastTriggerMs = now
        Log.i(TAG, "accepted WeChat screen-off notification")
        LockController.performScreenOff(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        rebind(this)
    }

    companion object {
        private const val TAG = "WeChatNotification"
        private const val WECHAT_PACKAGE = "com.tencent.mm"
        private const val COOLDOWN_MS = 10_000L

        fun matches(title: String?, text: String, sender: String): Boolean {
            val hasKeyword =
                text.contains("SCREEN_OFF", ignoreCase = true) ||
                    text.contains("息屏管家:息屏") ||
                    text.contains("息屏管家：息屏")
            if (!hasKeyword) return false
            val expectedSender = sender.trim()
            if (expectedSender.isNotEmpty() && title?.trim() != expectedSender) return false
            return true
        }

        fun rebind(context: Context) {
            try {
                NotificationListenerService.requestRebind(
                    ComponentName(context, WeChatNotificationService::class.java),
                )
                Log.i(TAG, "requested notification listener rebind")
            } catch (e: Exception) {
                Log.w(TAG, "requestRebind failed: ${e.message}")
            }
        }
    }
}
