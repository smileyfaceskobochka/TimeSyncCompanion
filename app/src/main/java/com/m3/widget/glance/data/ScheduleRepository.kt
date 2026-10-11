package com.m3.widget.glance.data

import android.content.ContentValues
import android.content.Context
import com.m3.widget.glance.data.db.ScheduleDatabaseHelper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * Repository orchestrating schedule data synchronization, SQLite persistence,
 * week and next_week schedule loading, favorites management, and settings.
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
     * Fetch schedule from TimeSyncBot API for N days (defaults to 3 for widget rolling window).
     */
    suspend fun fetchAndStoreDays(
        screen: String,
        targetName: String,
        startDate: LocalDate = LocalDate.now(),
        daysCount: Int = 3
    ): Result<Map<String, List<GroupedLessonItem>>> {
        return runCatching {
            val startDateStr = startDate.format(DateTimeFormatter.ISO_DATE)
            val resultMap = mutableMapOf<String, List<GroupedLessonItem>>()

            if (screen == "TEACHER") {
                val resp = TimeSyncBotApiClient.getTeacherSchedule(
                    teacherName = targetName,
                    days = daysCount,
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
                    days = daysCount,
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

            resultMap
        }
    }

    /**
     * Convenience method for rolling 3-day window sync.
     */
    suspend fun fetchAndStoreScheduleFor3Days(
        screen: String,
        targetName: String,
        startDate: LocalDate = LocalDate.now()
    ): Result<Map<String, List<GroupedLessonItem>>> {
        val result = fetchAndStoreDays(screen, targetName, startDate, daysCount = 3)
        if (result.isSuccess) {
            val startDateStr = startDate.format(DateTimeFormatter.ISO_DATE)
            dbHelper.deleteDaysBefore(startDateStr)
        }
        return result
    }

    /**
     * Fetch entire week schedule (Monday through Saturday) for current week or next week.
     */
    suspend fun fetchWeekSchedule(
        screen: String,
        targetName: String,
        isNextWeek: Boolean
    ): Result<Map<String, List<GroupedLessonItem>>> {
        val today = LocalDate.now()
        val baseMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val targetMonday = if (isNextWeek) baseMonday.plusWeeks(1L) else baseMonday

        return fetchAndStoreDays(screen, targetName, startDate = targetMonday, daysCount = 7)
    }

    /**
     * Filter or customize lessons according to user's selected subgroup.
     */
    fun filterLessonsBySubgroup(
        lessons: List<GroupedLessonItem>,
        preferredSubgroup: Int
    ): List<GroupedLessonItem> {
        if (preferredSubgroup <= 0) return lessons

        return lessons.mapNotNull { item ->
            if (item.details.isEmpty()) {
                item
            } else {
                val matchingDetails = item.details.filter { d ->
                    d.subgroup == null || d.subgroup.contains("$preferredSubgroup")
                }
                if (matchingDetails.isEmpty()) {
                    null
                } else {
                    item.copy(
                        details = matchingDetails,
                        count = matchingDetails.size,
                        location = matchingDetails.firstOrNull()?.location ?: item.location
                    )
                }
            }
        }
    }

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

    // ================= Favorites =================

    fun getFavorites(): List<FavoriteItem> = dbHelper.getFavorites()

    fun isFavorite(type: String, name: String): Boolean = dbHelper.isFavorite(type, name)

    fun toggleFavorite(type: String, name: String): Boolean {
        return if (dbHelper.isFavorite(type, name)) {
            dbHelper.removeFavorite(type, name)
            false
        } else {
            dbHelper.addFavorite(type, name)
            true
        }
    }

    // ================= User Settings =================

    fun getActiveSubgroup(): Int {
        return dbHelper.getSetting("active_subgroup", "0").toIntOrNull() ?: 0
    }

    fun setActiveSubgroup(subgroup: Int) {
        dbHelper.setSetting("active_subgroup", subgroup.toString())
    }

    fun getNotifyDaily(): Boolean {
        return dbHelper.getSetting("notify_daily", "true").toBoolean()
    }

    fun setNotifyDaily(value: Boolean) {
        dbHelper.setSetting("notify_daily", value.toString())
    }

    fun getNotifyBeforeLesson(): Boolean {
        return dbHelper.getSetting("notify_before_lesson", "true").toBoolean()
    }

    fun setNotifyBeforeLesson(value: Boolean) {
        dbHelper.setSetting("notify_before_lesson", value.toString())
    }

    fun getNotifyBeforeMinutes(): Int {
        return dbHelper.getSetting("notify_before_minutes", "15").toIntOrNull() ?: 15
    }

    fun setNotifyBeforeMinutes(minutes: Int) {
        dbHelper.setSetting("notify_before_minutes", minutes.toString())
    }
}
