package com.familycare.screenkeeper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** Restarts the polling service and re-arms alarms after a reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WeChatNotificationService.rebind(context)
        ScheduleManager.rearm(context)
        if (PollingService.shouldRun(context)) {
            try {
                PollingService.start(context)
            } catch (e: Exception) {
                Log.w(TAG, "failed to start PollingService on boot: ${e.message}")
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
