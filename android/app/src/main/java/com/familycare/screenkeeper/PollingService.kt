package com.familycare.screenkeeper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Foreground service that polls the server and executes incoming commands. */
class PollingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null
    private var inForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        val configured = Prefs.isConfigured(this)
        val initialText = if (configured) "正在连接服务器…" else "待命中：微信触发（未连接服务器）"
        try {
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(initialText), fgType)
            inForeground = true
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed: ${e.message}")
            if (!inForeground) {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        Prefs.setRunning(this, true)
        // Re-arm any persisted schedule immediately in case of a cold start.
        ScheduleManager.rearm(this)
        if (configured && (loopJob == null || loopJob?.isActive != true)) {
            loopJob = scope.launch { pollLoop() }
        }
        return START_STICKY
    }

    private suspend fun pollLoop() {
        var intervalMs = 5000L
        while (scope.isActive) {
            val result = runCatching { ApiClient.poll(this) }.getOrNull()
            if (result != null) {
                intervalMs = result.pollIntervalSec.coerceIn(2, 60) * 1000L
                for (cmd in result.commands) execute(cmd)
                Prefs.setLockBehavior(this, result.pauseMediaOnLock, result.muteOnLock)
                ScheduleManager.apply(
                    this,
                    result.dailyEnabled,
                    result.dailyTime,
                    result.onceAtMs,
                )
                updateNotification("已连接 · ${Prefs.deviceName(this)}")
            } else {
                updateNotification("连接失败，重试中…")
            }
            delay(intervalMs)
        }
    }

    private fun execute(cmd: Command) {
        when (cmd.type) {
            "lock" -> LockController.performScreenOff(this)
            "brightness" -> cmd.value?.let { LockController.setBrightnessPercent(this, it) }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "后台运行",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "保持息屏管家在后台运行" }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("息屏管家运行中")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(text))
    }

    override fun onDestroy() {
        Prefs.setRunning(this, false)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PollingService"
        private const val CHANNEL_ID = "screenkeeper_service"
        private const val NOTIF_ID = 42

        fun shouldRun(context: Context): Boolean =
            !Prefs.userStopped(context) &&
                (Prefs.isConfigured(context) || WeChatNotificationService.isEnabled(context))

        fun start(context: Context) {
            val intent = Intent(context, PollingService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PollingService::class.java))
        }
    }
}
