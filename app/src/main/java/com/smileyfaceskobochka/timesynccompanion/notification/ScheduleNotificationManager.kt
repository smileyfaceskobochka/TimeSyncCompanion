package com.smileyfaceskobochka.timesynccompanion.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.smileyfaceskobochka.timesynccompanion.MainActivity
import com.smileyfaceskobochka.timesynccompanion.R
import com.smileyfaceskobochka.timesynccompanion.data.GroupedLessonItem

/**
 * Android Notification Manager providing local push notifications matching TimeSyncBot features:
 * 1. Morning schedule digest ("Ежедневное расписание на день")
 * 2. Pre-lesson alert ("Оповещение за 15 минут до начала пары")
 */
object ScheduleNotificationManager {

    const val CHANNEL_DAILY = "timesync_daily_channel"
    const val CHANNEL_LESSONS = "timesync_lessons_channel"
    const val CHANNEL_NOTES = "timesync_notes_channel"

    private const val NOTIF_ID_DAILY = 1001
    private const val NOTIF_ID_LESSON_BASE = 2000
    private const val NOTIF_ID_NOTE_BASE = 4000

    fun initChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val dailyChannel = NotificationChannel(
                CHANNEL_DAILY,
                "Утренний дайджест пар",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Ежедневное расписание занятий на день"
            }

            val lessonsChannel = NotificationChannel(
                CHANNEL_LESSONS,
                "Напоминания перед парами",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Оповещения о начале пары и аудитории"
            }

            val notesChannel = NotificationChannel(
                CHANNEL_NOTES,
                "Напоминания из заметок",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Локальные напоминания, созданные в разделе «Заметки»"
            }

            notificationManager.createNotificationChannel(dailyChannel)
            notificationManager.createNotificationChannel(lessonsChannel)
            notificationManager.createNotificationChannel(notesChannel)
        }
    }

    /**
     * Post morning schedule summary notification.
     */
    fun showDailyDigestNotification(
        context: Context,
        targetName: String,
        lessons: List<GroupedLessonItem>
    ) {
        initChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = "📚 Расписание на сегодня: $targetName"
        val contentText: String
        val bigText: String

        if (lessons.isEmpty()) {
            contentText = "Сегодня занятий нет. Свободный день!"
            bigText = contentText
        } else {
            val firstLesson = lessons.first()
            contentText = "Сегодня ${lessons.size} пар(ы). Первая пара в ${firstLesson.time}: ${firstLesson.subject}"
            val lines = lessons.map { item ->
                val loc = item.location?.let { " • ауд. $it" } ?: ""
                "${item.pairNumber ?: 1} пара (${item.time}): ${item.subject}$loc"
            }
            bigText = lines.joinToString("\n")
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_DAILY)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_DAILY, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    /**
     * Post pre-lesson alert notification (e.g. 15 minutes before pair start).
     */
    fun showPreLessonAlert(
        context: Context,
        lesson: GroupedLessonItem,
        minutesBefore: Int = 15
    ) {
        initChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            lesson.pairNumber ?: 1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val loc = lesson.location?.let { " в ауд. $it" } ?: ""
        val type = lesson.classType?.let { " ($it)" } ?: ""
        val title = "⏰ Через $minutesBefore минут: ${lesson.pairNumber ?: 1} пара"
        val body = "${lesson.subject}$type$loc • Время: ${lesson.time}"

        val builder = NotificationCompat.Builder(context, CHANNEL_LESSONS)
            .setSmallIcon(R.drawable.ic_schedule)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notifId = NOTIF_ID_LESSON_BASE + (lesson.pairNumber ?: 1)
        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    /**
     * Post immediate test notification to verify system notification permissions and channel setup.
     */
    fun showTestNotification(context: Context) {
        initChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            999,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_LESSONS)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle("🔔 TimeSync: Тестовое оповещение")
            .setContentText("Уведомления работают штатно! Вы будете получать напоминания перед парами.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Уведомления успешно подключены! Приложение TimeSync Companion будет заблаговременно сообщать о начале занятий и номерах аудиторий."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(9999, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    /**
     * Post a note reminder notification (client-local notes feature).
     */
    fun showNoteNotification(
        context: Context,
        noteId: Long,
        title: String,
        text: String
    ) {
        initChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (noteId % Int.MAX_VALUE).toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_NOTES)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle(title.ifBlank { "📝 Заметка" })
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notifId = NOTIF_ID_NOTE_BASE + (noteId % 100000).toInt()
        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }
}
