package com.familycare.screenkeeper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the polling service and re-arms alarms after a reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WeChatNotificationService.rebind(context)
        if (Prefs.isRunning(context) && Prefs.isConfigured(context)) {
            PollingService.start(context)
            ScheduleManager.rearm(context)
        }
    }
}
