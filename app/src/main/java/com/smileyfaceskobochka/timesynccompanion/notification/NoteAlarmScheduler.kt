package com.smileyfaceskobochka.timesynccompanion.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.smileyfaceskobochka.timesynccompanion.data.ScheduleRepository
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Exact-alarm scheduler for client-local notes (reminders).
 * Each future, non-done note gets one RTC_WAKEUP alarm keyed by its DB id.
 *
 * On API 31+ the system may deny USE_EXACT_ALARM / SCHEDULE_EXACT_ALARM —
 * in that case we silently fall back to setAndAllowWhileIdle (inexact window),
 * so reminders still arrive, just a bit less precisely.
 */
object NoteAlarmScheduler {

    private const val REQUEST_CODE_BASE = 5000

    /** Can the OS schedule exact alarms right now? */
    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun scheduleAll(context: Context, repository: ScheduleRepository? = null) {
        val repo = repository ?: ScheduleRepository(context)
        cancelAll(context)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val exactAllowed = canScheduleExactAlarms(context)

        for ((noteId, noteTime) in repo.run {
            getNotes()
                .filter { !it.isDone }
                .filter {
                    try {
                        LocalDateTime.parse(it.noteTime)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli() > System.currentTimeMillis()
                    } catch (e: Exception) { false }
                }
                .map { it.id to it.noteTime }
        }) {
            val triggerMillis = try {
                LocalDateTime.parse(noteTime)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            } catch (e: Exception) {
                continue
            }

            val intent = Intent(context, NoteAlarmReceiver::class.java).apply {
                putExtra("note_id", noteId)
                putExtra("note_time", noteTime)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + (noteId % 100000).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (exactAllowed) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                }
            } catch (e: SecurityException) {
                // Exact alarm permission revoked between check and call — degrade quietly
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        }
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        // Notes are user-managed; iterate through all currently stored ids (past and future)
        val dbHelper = try {
            com.smileyfaceskobochka.timesynccompanion.data.db.ScheduleDatabaseHelper.getInstance(context)
        } catch (e: Exception) {
            return
        }
        for (note in dbHelper.getNotes()) {
            val intent = Intent(context, NoteAlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + (note.id % 100000).toInt(),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }
}
