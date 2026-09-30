package com.familycare.screenkeeper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** Fires on a scheduled screen-off; locks the device and re-arms the daily alarm. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(ScheduleManager.EXTRA_KIND)
        Log.i("AlarmReceiver", "alarm fired: $kind")
        LockController.performScreenOff(context)
        // Re-arm so the daily alarm rolls to tomorrow and past one-offs are dropped.
        ScheduleManager.rearm(context)
    }
}
