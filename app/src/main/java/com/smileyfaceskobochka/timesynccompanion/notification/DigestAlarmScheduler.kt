package com.smileyfaceskobochka.timesynccompanion.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.smileyfaceskobochka.timesynccompanion.data.ScheduleRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Exact daily digest alarm, replacing the drifting 24h WorkManager delivery:
 * the "Утренний дайджест" notification is now fired at the user-configured
 * notify_daily_time (default 07:30) every day via AlarmManager RTC_WAKEUP,
 * and re-registers itself for the next day on each run.
 *
 * The receiver reads today's already-cached lessons from SQLite (fast, no network)
 * so it stays lightweight under Doze.
 */
object DigestAlarmScheduler {

    private const val REQUEST_CODE = 6000

    fun schedule(context: Context, repository: ScheduleRepository? = null) {
        val repo = repository ?: ScheduleRepository(context)

        if (!repo.getNotifyDaily()) {
            cancel(context)
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val nextTrigger = resolveNextTriggerMillis(repo.getNotifyDailyTime())
        if (nextTrigger == null) {
            cancel(context)
            return
        }

        val intent = Intent(context, DigestAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    alarmManager.canScheduleExactAlarms()
            if (exactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pendingIntent)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DigestAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    /** Next occurrence of HH:MM; if it already passed today (or within 1 min), target tomorrow. */
    private fun resolveNextTriggerMillis(hhmm: String): Long? {
        return try {
            val (h, m) = hhmm.split(":").map { it.trim().toInt() }
            val todayAt = LocalDate.now().atTime(LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59)))
            val millis = todayAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (millis > System.currentTimeMillis() + 60_000L || millis == Long.MIN_VALUE) {
                millis
            } else {
                todayAt.plusDays(1).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        } catch (e: Exception) {
            null
        }
    }
}
