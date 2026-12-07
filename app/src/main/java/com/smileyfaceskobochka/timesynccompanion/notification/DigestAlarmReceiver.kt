package com.smileyfaceskobochka.timesynccompanion.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smileyfaceskobochka.timesynccompanion.data.ScheduleRepository
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Daily digest at notify_daily_time. Reads today's cached lessons from SQLite
 * (no network needed) and re-arms itself for tomorrow — fixes the old
 * "digest arrives whenever WorkManager feels like it" bug.
 */
class DigestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repository = ScheduleRepository(context)
        val group = repository.getDefaultGroup()
        val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        val lessons = repository.getGroupedLessons("STUDENT", group, todayStr) ?: emptyList()

        if (repository.getNotifyDaily()) {
            ScheduleNotificationManager.showDailyDigestNotification(context, group, lessons)
        }

        // Self-reschedule for tomorrow (exact alarms don't repeat)
        DigestAlarmScheduler.schedule(context, repository)
    }
}
