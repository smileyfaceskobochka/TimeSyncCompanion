package com.smileyfaceskobochka.timesynccompanion.worker

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.smileyfaceskobochka.timesynccompanion.data.ScheduleRepository
import com.smileyfaceskobochka.timesynccompanion.widget.TimeSyncCompanionWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * AndroidX WorkManager Worker that executes daily background synchronization of the 3-day schedule
 * into local SQLite and updates all active Material 3 Glance widgets.
 */
class DailyScheduleSyncWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val PERIODIC_WORK_NAME = "timesyncbot_daily_schedule_sync"
        const val ONE_TIME_WORK_NAME = "timesyncbot_immediate_schedule_sync"
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val repository = ScheduleRepository(appContext)
            val manager = GlanceAppWidgetManager(appContext)
            val glanceIds = manager.getGlanceIds(TimeSyncCompanionWidget::class.java)
            val today = LocalDate.now()

            val groupsToSync = mutableSetOf<String>()
            val teachersToSync = mutableSetOf<String>()

            // Always ensure default targets are tracked
            groupsToSync.add(repository.getDefaultGroup())
            teachersToSync.add(repository.getDefaultTeacher())

            // Inspect all placed widgets to fetch what the user actually has configured
            for (glanceId in glanceIds) {
                val prefs = getAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId)
                prefs[TimeSyncCompanionWidget.KEY_GROUP_NAME]?.let { groupsToSync.add(it) }
                prefs[TimeSyncCompanionWidget.KEY_TEACHER_NAME]?.let { teachersToSync.add(it) }
            }

            // Sync 3 days for all active groups
            for (group in groupsToSync) {
                repository.fetchAndStoreScheduleFor3Days("STUDENT", group, today)
            }

            // Sync 3 days for all active teachers
            for (teacher in teachersToSync) {
                repository.fetchAndStoreScheduleFor3Days("TEACHER", teacher, today)
            }

            // Update all active widget views directly from SQLite
            for (glanceId in glanceIds) {
                val prefs = getAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId)
                val screen = prefs[TimeSyncCompanionWidget.KEY_SCREEN] ?: "STUDENT"
                val dayOffset = (prefs[TimeSyncCompanionWidget.KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
                val targetName = if (screen == "TEACHER") {
                    prefs[TimeSyncCompanionWidget.KEY_TEACHER_NAME] ?: "Долженкова М.Л."
                } else {
                    prefs[TimeSyncCompanionWidget.KEY_GROUP_NAME] ?: repository.getDefaultGroup()
                }

                val targetDate = today.plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
                val lessons = repository.getGroupedLessons(screen, targetName, targetDate) ?: emptyList()
                val jsonStr = Json.encodeToString(repository.applyScheduleFilters(lessons, screen))

                updateAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId) { p ->
                    p.toMutablePreferences().apply {
                        this[TimeSyncCompanionWidget.KEY_LESSONS_CACHE] = jsonStr
                    }
                }
                TimeSyncCompanionWidget().update(appContext, glanceId)
            }

            val primaryGroup = groupsToSync.firstOrNull() ?: repository.getDefaultGroup()
            val todayStr = today.format(DateTimeFormatter.ISO_DATE)
            val todayLessons = repository.getGroupedLessons("STUDENT", primaryGroup, todayStr) ?: emptyList()

            // NOTE: the morning digest notification is intentionally NOT posted here.
            // It is delivered by DigestAlarmScheduler/DigestAlarmReceiver at the exact
            // user-configured notify_daily_time (AlarmManager), which fixes the
            // "digest arrives whenever WorkManager runs" drift bug.

            // Schedule pre-lesson alarms for today's pairs
            if (repository.getNotifyBeforeLesson() && todayLessons.isNotEmpty()) {
                com.smileyfaceskobochka.timesynccompanion.notification.LessonAlarmScheduler.scheduleAlertsForToday(
                    appContext,
                    todayLessons,
                    repository
                )
            }

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }
}
