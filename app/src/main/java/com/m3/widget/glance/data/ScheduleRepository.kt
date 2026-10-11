package com.m3.widget.glance.data

import android.content.ContentValues
import android.content.Context
import com.m3.widget.glance.data.db.ScheduleDatabaseHelper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Repository orchestrating 3-day schedule data synchronization, SQLite persistence,
 * and grouping logic for Material 3 Glance widgets.
 */
class ScheduleRepository(private val context: Context) {

    private val dbHelper = ScheduleDatabaseHelper.getInstance(context)
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Get grouped lessons from SQLite for a specific screen, target, and date.
     * Returns null if the date is not cached in SQLite.
     */
    fun getGroupedLessons(screen: String, targetName: String, date: String): List<GroupedLessonItem>? {
        val rawJson = dbHelper.getGroupedLessonsJson(screen, targetName, date) ?: return null
        return try {
            json.decodeFromString<List<GroupedLessonItem>>(rawJson)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Check if a specific date is already cached in SQLite.
     */
    fun hasScheduleForDate(screen: String, targetName: String, date: String): Boolean {
        return dbHelper.hasCachedDay(screen, targetName, date)
    }

    /**
     * Fetch schedule from TimeSyncBot API for 3 days starting from startDate,
     * transform lessons into combined grouped format, and persist transactionally into SQLite.
     */
    suspend fun fetchAndStoreScheduleFor3Days(
        screen: String,
        targetName: String,
        startDate: LocalDate = LocalDate.now()
    ): Result<Map<String, List<GroupedLessonItem>>> {
        return runCatching {
            val startDateStr = startDate.format(DateTimeFormatter.ISO_DATE)
            val resultMap = mutableMapOf<String, List<GroupedLessonItem>>()

            if (screen == "TEACHER") {
                val resp = TimeSyncBotApiClient.getTeacherSchedule(
                    teacherName = targetName,
                    days = 3,
                    date = startDateStr
                )

                for (daySchedule in resp.schedule) {
                    val date = daySchedule.date
                    val rawLessons = daySchedule.lessons
                    val groupedItems = groupTeacherLessons(rawLessons)

                    val lessonValues = rawLessons.map { l ->
                        ContentValues().apply {
                            put(ScheduleDatabaseHelper.COL_LESSON_PAIR_NUM, l.pairNumber)
                            put(ScheduleDatabaseHelper.COL_LESSON_START_TIME, l.startTime)
                            put(ScheduleDatabaseHelper.COL_LESSON_END_TIME, l.endTime)
                            put(ScheduleDatabaseHelper.COL_LESSON_SUBJECT, l.subject)
                            put(ScheduleDatabaseHelper.COL_LESSON_CLASS_TYPE, l.classType)
                            put(ScheduleDatabaseHelper.COL_LESSON_BUILDING, l.building)
                            put(ScheduleDatabaseHelper.COL_LESSON_ROOM, l.room)
                            put(ScheduleDatabaseHelper.COL_LESSON_GROUP_NAME, l.groupName)
                            put(ScheduleDatabaseHelper.COL_LESSON_SUBGROUP, l.subgroup?.toString())
                        }
                    }

                    dbHelper.saveDaySchedule(
                        screen = screen,
                        targetName = targetName,
                        date = date,
                        groupedLessonsJson = json.encodeToString(groupedItems),
                        lessonsCount = rawLessons.size,
                        individualLessons = lessonValues
                    )
                    resultMap[date] = groupedItems
                }
            } else {
                val resp = TimeSyncBotApiClient.getGroupSchedule(
                    groupName = targetName,
                    days = 3,
                    date = startDateStr
                )

                for (daySchedule in resp.schedule) {
                    val date = daySchedule.date
                    val rawLessons = daySchedule.lessons
                    val groupedItems = groupStudentLessons(rawLessons)

                    val lessonValues = rawLessons.map { l ->
                        ContentValues().apply {
                            put(ScheduleDatabaseHelper.COL_LESSON_PAIR_NUM, l.pairNumber)
                            put(ScheduleDatabaseHelper.COL_LESSON_START_TIME, l.startTime)
                            put(ScheduleDatabaseHelper.COL_LESSON_END_TIME, l.endTime)
                            put(ScheduleDatabaseHelper.COL_LESSON_SUBJECT, l.subject)
                            put(ScheduleDatabaseHelper.COL_LESSON_CLASS_TYPE, l.classType)
                            put(ScheduleDatabaseHelper.COL_LESSON_TEACHER, l.teacher)
                            put(ScheduleDatabaseHelper.COL_LESSON_BUILDING, l.building)
                            put(ScheduleDatabaseHelper.COL_LESSON_ROOM, l.room)
                            put(ScheduleDatabaseHelper.COL_LESSON_SUBGROUP, l.subgroup?.toString())
                        }
                    }

                    dbHelper.saveDaySchedule(
                        screen = screen,
                        targetName = targetName,
                        date = date,
                        groupedLessonsJson = json.encodeToString(groupedItems),
                        lessonsCount = rawLessons.size,
                        individualLessons = lessonValues
                    )
                    resultMap[date] = groupedItems
                }
            }

            // Clean up obsolete records older than startDate
            dbHelper.deleteDaysBefore(startDateStr)

            resultMap
        }
    }

    /**
     * Group teacher raw lessons into UI items (collapsible subgroups/rooms).
     */
    private fun groupTeacherLessons(rawLessons: List<TeacherLesson>): List<GroupedLessonItem> {
        val result = mutableListOf<GroupedLessonItem>()
        val grouped = rawLessons.groupBy { "${it.pairNumber ?: 0}__${it.subject.trim()}" }
        var idx = 0

        for ((_, list) in grouped) {
            val first = list.first()
            val timeStr = if (!first.startTime.isNullOrBlank() && !first.endTime.isNullOrBlank()) {
                "${first.startTime}-${first.endTime}"
            } else first.startTime ?: ""

            val details = list.map { l ->
                val loc = when {
                    l.building != null && l.room != null -> "${l.building}-${l.room}"
                    l.room != null -> "ауд. ${l.room}"
                    else -> null
                }
                SubgroupDetail(
                    subgroup = l.groupName,
                    teacher = null,
                    location = loc,
                    classType = l.classType
                )
            }

            val commonLoc = if (details.mapNotNull { it.location }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.location }
            } else null

            val commonGroup = if (details.mapNotNull { it.subgroup }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.subgroup }
            } else null

            result.add(
                GroupedLessonItem(
                    id = "item_${first.pairNumber}_$idx",
                    pairNumber = first.pairNumber,
                    time = timeStr,
                    subject = first.subject,
                    classType = first.classType,
                    location = commonLoc,
                    secondaryInfo = commonGroup ?: "${list.size} групп(ы)",
                    count = list.size,
                    details = details
                )
            )
            idx++
        }
        return result
    }

    /**
     * Group student raw lessons into UI items (collapsible subgroups/teachers/rooms).
     */
    private fun groupStudentLessons(rawLessons: List<StudentLesson>): List<GroupedLessonItem> {
        val result = mutableListOf<GroupedLessonItem>()
        val grouped = rawLessons.groupBy { "${it.pairNumber ?: 0}__${it.subject.trim()}" }
        var idx = 0

        for ((_, list) in grouped) {
            val first = list.first()
            val timeStr = if (!first.startTime.isNullOrBlank() && !first.endTime.isNullOrBlank()) {
                "${first.startTime}-${first.endTime}"
            } else first.startTime ?: ""

            val details = list.map { l ->
                val loc = when {
                    l.building != null && l.room != null -> "${l.building}-${l.room}"
                    l.room != null -> "ауд. ${l.room}"
                    else -> null
                }
                val subLabel = if (l.subgroup != null) "${l.subgroup} подгр." else null
                SubgroupDetail(
                    subgroup = subLabel,
                    teacher = l.teacher,
                    location = loc,
                    classType = l.classType
                )
            }

            val commonTeacher = if (details.mapNotNull { it.teacher }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.teacher }
            } else null

            val commonLoc = if (details.mapNotNull { it.location }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.location }
            } else null

            result.add(
                GroupedLessonItem(
                    id = "item_${first.pairNumber}_$idx",
                    pairNumber = first.pairNumber,
                    time = timeStr,
                    subject = first.subject,
                    classType = first.classType,
                    location = commonLoc,
                    secondaryInfo = commonTeacher ?: "${list.size} подгрупп(ы)",
                    count = list.size,
                    details = details
                )
            )
            idx++
        }
        return result
    }

    /**
     * Returns a human-readable status of the cached days in SQLite.
     */
    fun getCacheStatusSummary(screen: String, targetName: String): String {
        val dates = dbHelper.getCachedDates(screen, targetName)
        val lastUpdate = dbHelper.getLastUpdatedTimestamp(screen, targetName)

        if (dates.isEmpty()) {
            return "Кэш SQLite пуст (нет сохранённых дней)"
        }

        val updateTimeStr = if (lastUpdate != null) {
            val instant = java.time.Instant.ofEpochMilli(lastUpdate)
            val zdt = instant.atZone(java.time.ZoneId.systemDefault())
            zdt.format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))
        } else "—"

        return "SQLite кэш: ${dates.size} дн. (${dates.joinToString(", ")}) • Обновлено: $updateTimeStr"
    }

    fun getLastUpdatedTimestamp(screen: String, targetName: String): Long? {
        return dbHelper.getLastUpdatedTimestamp(screen, targetName)
    }
}
