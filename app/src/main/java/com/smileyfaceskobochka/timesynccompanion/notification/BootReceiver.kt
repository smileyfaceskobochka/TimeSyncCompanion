package com.smileyfaceskobochka.timesynccompanion.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * After a reboot every AlarmManager registration is lost —
 * this receiver re-arms both note reminders and the daily digest.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != "android.intent.action.QUICKBOOT_POWERON") return

        NoteAlarmScheduler.scheduleAll(context)
        DigestAlarmScheduler.schedule(context)
    }
}
