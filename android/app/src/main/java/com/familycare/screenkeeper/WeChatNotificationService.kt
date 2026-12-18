package com.familycare.screenkeeper

import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat

/** Optional China-friendly trigger for an explicit WeChat notification command. */
class WeChatNotificationService : NotificationListenerService() {
    private var lastTriggerMs = 0L
    private var lastNotificationId: String? = null

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != WECHAT_PACKAGE) return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()
        val body = extras.getCharSequence("android.text")?.toString()?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence("android.bigText")?.toString().orEmpty()
        if (!matches(title, body, Prefs.wechatSender(this))) return
        val notificationId = "${sbn.key}:${sbn.notification.`when`}"
        if (notificationId == lastNotificationId) return
        lastNotificationId = notificationId
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < COOLDOWN_MS) return
        lastTriggerMs = now
        Log.i(TAG, "accepted WeChat screen-off notification")
        LockController.performScreenOff(this)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (PollingService.shouldRun(this)) {
            try {
                PollingService.start(this)
            } catch (e: Exception) {
                Log.w(TAG, "failed to start PollingService on listener connected: ${e.message}")
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        rebind(this)
    }

    companion object {
        private const val TAG = "WeChatNotification"
        private const val WECHAT_PACKAGE = "com.tencent.mm"
        private const val COOLDOWN_MS = 10_000L
        private val UNREAD_PREFIX_REGEX = Regex("""^\[\d+条\]""")

        fun matches(title: String?, body: String, sender: String): Boolean {
            var remaining = body.replace(UNREAD_PREFIX_REGEX, "").trimStart()
            val trimmedTitle = title?.trim().orEmpty()
            if (trimmedTitle.isNotEmpty()) {
                remaining = when {
                    remaining.startsWith("$trimmedTitle:") -> remaining.removePrefix("$trimmedTitle:")
                    remaining.startsWith("$trimmedTitle：") -> remaining.removePrefix("$trimmedTitle：")
                    else -> remaining
                }
            }
            val normalized = remaining.filterNot { it.isWhitespace() }
            val hasKeyword =
                normalized.equals("SCREEN_OFF", ignoreCase = true) ||
                    normalized == "息屏管家:息屏" ||
                    normalized == "息屏管家：息屏"
            if (!hasKeyword) return false
            val expectedSender = sender.trim()
            if (expectedSender.isNotEmpty() && trimmedTitle != expectedSender) return false
            return true
        }

        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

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
