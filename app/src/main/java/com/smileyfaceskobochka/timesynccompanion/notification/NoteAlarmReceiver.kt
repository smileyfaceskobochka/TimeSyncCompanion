package com.smileyfaceskobochka.timesynccompanion.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fired by AlarmManager at the exact note time.
 * Reads the note from SQLite (so cancellations/deletions after scheduling are respected)
 * and posts the reminder notification.
 */
class NoteAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getLongExtra("note_id", -1L)
        if (noteId <= 0) return

        val repository = com.smileyfaceskobochka.timesynccompanion.data.ScheduleRepository(context)
        val note = repository.getNotes().firstOrNull { it.id == noteId } ?: return
        if (note.isDone) return

        ScheduleNotificationManager.showNoteNotification(
            context = context,
            noteId = note.id,
            title = note.title,
            text = note.text
        )
    }
}
