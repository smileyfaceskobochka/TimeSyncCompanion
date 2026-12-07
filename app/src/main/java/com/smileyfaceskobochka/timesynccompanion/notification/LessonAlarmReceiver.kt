package com.smileyfaceskobochka.timesynccompanion.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smileyfaceskobochka.timesynccompanion.data.GroupedLessonItem

/**
 * BroadcastReceiver triggered by AlarmManager to post pre-lesson alert notifications.
 */
class LessonAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pairNumber = intent.getIntExtra("pair_number", 1)
        val subject = intent.getStringExtra("subject") ?: "Занятие"
        val classType = intent.getStringExtra("class_type")
        val location = intent.getStringExtra("location")
        val time = intent.getStringExtra("time") ?: ""
        val minutesBefore = intent.getIntExtra("minutes_before", 15)

        val lesson = GroupedLessonItem(
            id = "alarm_$pairNumber",
            pairNumber = pairNumber,
            time = time,
            subject = subject,
            classType = classType,
            location = location,
            secondaryInfo = null,
            count = 1
        )

        ScheduleNotificationManager.showPreLessonAlert(
            context = context,
            lesson = lesson,
            minutesBefore = minutesBefore
        )
    }
}
