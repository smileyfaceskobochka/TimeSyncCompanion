package com.smileyfaceskobochka.timesynccompanion.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.smileyfaceskobochka.timesynccompanion.data.GroupedLessonItem
import com.smileyfaceskobochka.timesynccompanion.data.ScheduleRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Schedules exact pre-lesson alarms for today's classes using Android AlarmManager.
 */
object LessonAlarmScheduler {

    private const val REQUEST_CODE_BASE = 3000

    fun scheduleAlertsForToday(
        context: Context,
        lessons: List<GroupedLessonItem>,
        repository: ScheduleRepository
    ) {
        if (!repository.getNotifyBeforeLesson()) {
            cancelAllAlerts(context)
            return
        }

        val minutesBefore = repository.getNotifyBeforeMinutes()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val today = LocalDate.now()

        for (lesson in lessons) {
            val pairNum = lesson.pairNumber ?: 1
            val startTime = parseStartTime(lesson.time, pairNum) ?: continue
            val alertDateTime = today.atTime(startTime).minusMinutes(minutesBefore.toLong())
            val alertMillis = alertDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

            if (alertMillis > System.currentTimeMillis()) {
                val intent = Intent(context, LessonAlarmReceiver::class.java).apply {
                    putExtra("pair_number", pairNum)
                    putExtra("subject", lesson.subject)
                    putExtra("class_type", lesson.classType)
                    putExtra("location", lesson.location)
                    putExtra("time", lesson.time)
                    putExtra("minutes_before", minutesBefore)
                }

                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    REQUEST_CODE_BASE + pairNum,
                    intent,
                    flags
                )

                try {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        alertMillis,
                        pendingIntent
                    )
                } catch (e: SecurityException) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun cancelAllAlerts(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        for (pairNum in 1..8) {
            val intent = Intent(context, LessonAlarmReceiver::class.java)
            val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + pairNum,
                intent,
                flags
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    private fun parseStartTime(timeStr: String, pairNum: Int): LocalTime? {
        val rawStart = timeStr.split("-", "—", " ").firstOrNull()?.trim()
        if (!rawStart.isNullOrBlank()) {
            val parts = rawStart.split(":")
            if (parts.size == 2) {
                val h = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (h != null && m != null && h in 0..23 && m in 0..59) {
                    return LocalTime.of(h, m)
                }
            }
        }

        // VyatSU pair schedule defaults fallback
        return when (pairNum) {
            1 -> LocalTime.of(8, 20)
            2 -> LocalTime.of(10, 5)
            3 -> LocalTime.of(11, 45)
            4 -> LocalTime.of(14, 0)
            5 -> LocalTime.of(15, 45)
            6 -> LocalTime.of(17, 20)
            7 -> LocalTime.of(18, 55)
            8 -> LocalTime.of(20, 30)
            else -> null
        }
    }
}
