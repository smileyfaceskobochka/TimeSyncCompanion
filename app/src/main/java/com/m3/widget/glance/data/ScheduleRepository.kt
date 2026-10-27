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

    init {
        TimeSyncBotApiClient.setBaseUrl(getApiBaseUrl())
    }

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
            val resolvedTarget = resolveCanonicalTarget(screen, targetName)
            val startDateStr = startDate.format(DateTimeFormatter.ISO_DATE)
            val resultMap = mutableMapOf<String, List<GroupedLessonItem>>()

            if (screen == "TEACHER") {
                val resp = TimeSyncBotApiClient.getTeacherSchedule(
                    teacherName = resolvedTarget,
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
                        targetName = resolvedTarget,
                        date = date,
                        groupedLessonsJson = json.encodeToString(groupedItems),
                        lessonsCount = rawLessons.size,
                        individualLessons = lessonValues
                    )
                    resultMap[date] = groupedItems
                }
            } else {
                val resp = TimeSyncBotApiClient.getGroupSchedule(
                    groupName = resolvedTarget,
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
                        targetName = resolvedTarget,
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
                    val distinctSubjects = matchingDetails.mapNotNull { it.subject }.distinct()
                    val title = if (distinctSubjects.size == 1) {
                        distinctSubjects.first()
                    } else if (distinctSubjects.size > 1) {
                        "По выбору (${distinctSubjects.size} напр.)"
                    } else {
                        item.subject
                    }
                    val secInfo = if (distinctSubjects.size > 1) {
                        distinctSubjects.joinToString(" • ")
                    } else {
                        matchingDetails.firstOrNull()?.teacher ?: item.secondaryInfo
                    }
                    item.copy(
                        subject = title,
                        secondaryInfo = secInfo,
                        details = matchingDetails,
                        count = matchingDetails.size,
                        location = matchingDetails.firstOrNull()?.location ?: item.location
                    )
                }
            }
        }
    }

    private fun cleanSubjectAndTeacher(rawSubject: String, rawTeacher: String?): Pair<String, String?> {
        val cleanSubj = rawSubject.trim().trimEnd('"', ' ', '.')
        if (!rawTeacher.isNullOrBlank()) {
            return cleanSubj to rawTeacher.trim()
        }
        val teacherRegex = Regex("""\s+([А-ЯЁ][а-яё]+(?:-[А-ЯЁ][а-яё]+)?\s+[А-ЯЁ]\.(?:\s?[А-ЯЁ]\.)?)\s*"?$""")
        val match = teacherRegex.find(cleanSubj)
        return if (match != null) {
            val teacher = match.groupValues[1].trim()
            val subject = cleanSubj.substring(0, match.range.first).trim().trimEnd('"', ' ', '.')
            subject to teacher
        } else {
            cleanSubj to null
        }
    }

    private fun groupTeacherLessons(rawLessons: List<TeacherLesson>): List<GroupedLessonItem> {
        val result = mutableListOf<GroupedLessonItem>()
        val grouped = rawLessons.groupBy { it.pairNumber ?: 0 }
        var idx = 0

        for ((pairNum, list) in grouped) {
            val first = list.first()
            val timeStr = if (!first.startTime.isNullOrBlank() && !first.endTime.isNullOrBlank()) {
                "${first.startTime}-${first.endTime}"
            } else first.startTime ?: ""

            val details = list.map { l ->
                val (cleanSubj, _) = cleanSubjectAndTeacher(l.subject, null)
                val loc = when {
                    l.building != null && l.room != null -> "${l.building}-${l.room}"
                    l.room != null -> "ауд. ${l.room}"
                    else -> null
                }
                SubgroupDetail(
                    subgroup = l.groupName,
                    teacher = null,
                    location = loc,
                    classType = l.classType,
                    subject = cleanSubj
                )
            }

            val distinctSubjects = details.mapNotNull { it.subject }.distinct()
            val commonLoc = if (details.mapNotNull { it.location }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.location }
            } else null

            val commonGroup = if (details.mapNotNull { it.subgroup }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.subgroup }
            } else null

            val title: String
            val classType: String?
            val secondaryInfo: String?

            if (distinctSubjects.size <= 1) {
                title = distinctSubjects.firstOrNull() ?: first.subject
                classType = first.classType
                secondaryInfo = commonGroup ?: "${list.size} групп(ы)"
            } else {
                title = "По выбору (${distinctSubjects.size} напр.)"
                classType = if (list.mapNotNull { it.classType }.distinct().size == 1) list.first().classType else "Траектории"
                secondaryInfo = distinctSubjects.joinToString(" • ")
            }

            result.add(
                GroupedLessonItem(
                    id = "item_${first.pairNumber ?: pairNum}_$idx",
                    pairNumber = first.pairNumber,
                    time = timeStr,
                    subject = title,
                    classType = classType,
                    location = commonLoc,
                    secondaryInfo = secondaryInfo,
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
        // Group lessons by pair number to collapse elective tracks at the same hour into a single card
        val grouped = rawLessons.groupBy { it.pairNumber ?: 0 }
        var idx = 0

        for ((pairNum, list) in grouped) {
            val first = list.first()
            val timeStr = if (!first.startTime.isNullOrBlank() && !first.endTime.isNullOrBlank()) {
                "${first.startTime}-${first.endTime}"
            } else first.startTime ?: ""

            val details = list.map { l ->
                val (cleanSubj, cleanTeacher) = cleanSubjectAndTeacher(l.subject, l.teacher)
                val loc = when {
                    l.building != null && l.room != null -> "${l.building}-${l.room}"
                    l.room != null -> "ауд. ${l.room}"
                    else -> null
                }
                val subLabel = if (l.subgroup != null) "${l.subgroup} подгр." else null
                SubgroupDetail(
                    subgroup = subLabel,
                    teacher = cleanTeacher,
                    location = loc,
                    classType = l.classType,
                    subject = cleanSubj
                )
            }

            val distinctSubjects = details.mapNotNull { it.subject }.distinct()
            val commonTeacher = if (details.mapNotNull { it.teacher }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.teacher }
            } else null

            val commonLoc = if (details.mapNotNull { it.location }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.location }
            } else null

            val title: String
            val classType: String?
            val secondaryInfo: String?

            if (distinctSubjects.size <= 1) {
                title = distinctSubjects.firstOrNull() ?: first.subject
                classType = first.classType
                secondaryInfo = commonTeacher ?: if (list.size > 1) "${list.size} подгрупп(ы)" else commonLoc
            } else {
                title = "По выбору (${distinctSubjects.size} напр.)"
                classType = if (list.mapNotNull { it.classType }.distinct().size == 1) list.first().classType else "Траектории"
                secondaryInfo = distinctSubjects.joinToString(" • ")
            }

            result.add(
                GroupedLessonItem(
                    id = "item_${first.pairNumber ?: pairNum}_$idx",
                    pairNumber = first.pairNumber,
                    time = timeStr,
                    subject = title,
                    classType = classType,
                    location = commonLoc,
                    secondaryInfo = secondaryInfo,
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

    // ================= Widget Filter Composition =================

    /**
     * Single composition point for widget/app schedule filtering:
     *  1. subgroup filter (existing behaviour, order preserved)
     *  2. tracked (favourite) subjects filter — applies only when the tracking
     *     list is non-empty AND the screen is STUDENT; when empty shows everything.
     */
    fun applyScheduleFilters(lessons: List<GroupedLessonItem>, screen: String = "STUDENT"): List<GroupedLessonItem> {
        val bySubgroup = filterLessonsBySubgroup(lessons, getActiveSubgroup())
        return filterLessonsByTrackedSubjects(bySubgroup, screen)
    }

    fun filterLessonsByTrackedSubjects(
        lessons: List<GroupedLessonItem>,
        screen: String = "STUDENT"
    ): List<GroupedLessonItem> {
        val tracked = getTrackedSubjects()
        if (screen != "STUDENT" || tracked.isEmpty()) return lessons

        val trackedExact = tracked.map { it.trim().lowercase() }.toSet()
        fun matches(subj: String): Boolean {
            val clean = subj.trim().lowercase()
            return trackedExact.any { t -> clean == t || clean.startsWith(t) || t.startsWith(clean) }
        }

        return lessons.mapNotNull { item ->
            val candidateDetails = item.details.mapNotNull { it.subject }
            val candidates = buildList {
                add(item.subject)
                addAll(candidateDetails)
            }
            // A grouped card ("По выбору") stays visible when any of its directions is tracked
            if (candidates.none { matches(it) }) return@mapNotNull null

            val isShortlist = item.count > 1 || item.details.size > 1
            val wholeTitleMatches = matches(item.subject)
            if (isShortlist && !wholeTitleMatches) {
                // Track picks specific directions inside the card — show the chosen
                // subject(s) instead of the generic "По выбору (N напр.)" title.
                val pinned = candidates.filter { it != item.subject && matches(it) }
                if (pinned.isNotEmpty()) {
                    return@mapNotNull item.copy(
                        subject = pinned.joinToString(" • "),
                        secondaryInfo = null
                    )
                }
            }
            item
        }
    }

    // ================= Tracked Subjects =================

    fun getTrackedSubjects(): List<String> = dbHelper.getTrackedSubjects()

    fun addTrackedSubject(subject: String) {
        dbHelper.addTrackedSubject(subject)
    }

    fun removeTrackedSubject(subject: String) {
        dbHelper.removeTrackedSubject(subject)
    }

    fun clearTrackedSubjects() {
        dbHelper.clearTrackedSubjects()
    }

    fun isTrackedSubject(subject: String): Boolean {
        val clean = subject.trim().lowercase()
        return getTrackedSubjects().any { it.trim().lowercase() == clean }
    }

    fun toggleTrackedSubject(subject: String): Boolean {
        return if (isTrackedSubject(subject)) {
            removeTrackedSubject(subject)
            false
        } else {
            addTrackedSubject(subject)
            true
        }
    }

    // ================= Notes (client-local only) =================

    fun getNotes(): List<NoteItem> = dbHelper.getNotes()

    fun addNote(text: String, noteTime: String): Long = dbHelper.addNote(text, noteTime)

    fun updateNote(id: Long, text: String, noteTime: String) = dbHelper.updateNote(id, text, noteTime)

    fun setNoteDone(id: Long, done: Boolean) = dbHelper.setNoteDone(id, done)

    fun deleteNote(id: Long) = dbHelper.deleteNote(id)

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

    fun getNotifyDailyTime(): String {
        return dbHelper.getSetting("notify_daily_time", "07:30")
    }

    fun setNotifyDailyTime(time: String) {
        dbHelper.setSetting("notify_daily_time", time)
    }

    // ================= Profile & Group Settings =================

    fun getDefaultGroup(): String {
        val saved = dbHelper.getSetting("default_group", "")
        if (saved.isNotBlank() && saved != "ИВТб-1301-06-00") {
            return saved
        }
        return "ИВТб-3301-05-00"
    }

    fun setDefaultGroup(group: String) {
        val clean = group.trim()
        if (clean.isNotBlank()) {
            dbHelper.setSetting("default_group", clean)
            if (!getIsTeacherMode()) {
                setSelectedQuery(clean)
            }
        }
    }

    fun getDefaultTeacher(): String {
        val saved = dbHelper.getSetting("default_teacher", "")
        if (saved.isNotBlank()) {
            return saved
        }
        return "Долженкова М.Л."
    }

    fun setDefaultTeacher(teacher: String) {
        val clean = teacher.trim()
        if (clean.isNotBlank()) {
            dbHelper.setSetting("default_teacher", clean)
            if (getIsTeacherMode()) {
                setSelectedQuery(clean)
            }
        }
    }

    /**
     * Resolves user typed query (group or teacher) to canonical casing if matching target exists.
     * Checks local favorites -> local SQLite cached targets -> remote API search.
     */
    suspend fun resolveCanonicalTarget(screen: String, input: String): String {
        val clean = input.trim()
        if (clean.isBlank()) return clean

        // 1. Check local favorites
        val favMatch = getFavorites().firstOrNull { it.type == screen && it.name.equals(clean, ignoreCase = true) }
        if (favMatch != null) return favMatch.name

        // 2. Check local SQLite cached targets
        val localTargets = dbHelper.getAllCachedTargets(screen)
        val localMatch = localTargets.firstOrNull { it.equals(clean, ignoreCase = true) }
        if (localMatch != null) return localMatch

        // 3. Check default settings
        if (screen == "TEACHER") {
            val defTeacher = getDefaultTeacher()
            if (defTeacher.equals(clean, ignoreCase = true)) return defTeacher
        } else {
            val defGroup = getDefaultGroup()
            if (defGroup.equals(clean, ignoreCase = true)) return defGroup
        }

        // 4. Remote API dynamic lookup for exact case-insensitive match
        return try {
            if (screen == "TEACHER") {
                val results = TimeSyncBotApiClient.searchTeachers(clean)
                results.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
            } else {
                val results = TimeSyncBotApiClient.searchGroups(clean)
                results.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
            }
        } catch (e: Exception) {
            clean
        }
    }

    // ================= Persistence for Selection =================

    fun getSelectedQuery(): String {
        val saved = dbHelper.getSetting("selected_query", "")
        if (saved.isBlank() || saved == "ИВТб-1301-06-00") {
            return getDefaultGroup()
        }
        return saved
    }

    fun setSelectedQuery(query: String) {
        if (query.isNotBlank()) {
            dbHelper.setSetting("selected_query", query.trim())
        }
    }

    fun getIsTeacherMode(): Boolean {
        return dbHelper.getSetting("is_teacher_mode", "false").toBoolean()
    }

    fun setIsTeacherMode(isTeacher: Boolean) {
        dbHelper.setSetting("is_teacher_mode", isTeacher.toString())
    }

    // ================= Theme Settings =================

    fun getThemeMode(): String {
        return dbHelper.getSetting("theme_mode", "system") // "system", "light", "dark"
    }

    fun setThemeMode(mode: String) {
        dbHelper.setSetting("theme_mode", mode)
    }

    fun getDynamicColor(): Boolean {
        return dbHelper.getSetting("dynamic_color", "true").toBoolean()
    }

    fun setDynamicColor(enabled: Boolean) {
        dbHelper.setSetting("dynamic_color", enabled.toString())
    }

    // ================= Display Preferences =================

    fun getShowTeachers(): Boolean {
        return dbHelper.getSetting("show_teachers", "true").toBoolean()
    }

    fun setShowTeachers(enabled: Boolean) {
        dbHelper.setSetting("show_teachers", enabled.toString())
    }

    fun getShowBuilding(): Boolean {
        return dbHelper.getSetting("show_building", "true").toBoolean()
    }

    fun setShowBuilding(enabled: Boolean) {
        dbHelper.setSetting("show_building", enabled.toString())
    }

    fun getShowWindows(): Boolean {
        return dbHelper.getSetting("show_windows", "true").toBoolean()
    }

    fun setShowWindows(enabled: Boolean) {
        dbHelper.setSetting("show_windows", enabled.toString())
    }

    fun getDefaultPeriodMode(): Int {
        return dbHelper.getSetting("default_period_mode", "0").toIntOrNull() ?: 0
    }

    fun setDefaultPeriodMode(mode: Int) {
        dbHelper.setSetting("default_period_mode", mode.toString())
    }

    fun clearScheduleCache() {
        dbHelper.clearAllScheduleCache()
    }

    // ================= API Host Settings =================

    fun getApiBaseUrl(): String {
        return dbHelper.getSetting("api_base_url", TimeSyncBotApiClient.DEFAULT_BASE_URL)
    }

    fun setApiBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.isNotBlank()) {
            dbHelper.setSetting("api_base_url", clean)
            TimeSyncBotApiClient.setBaseUrl(clean)
        }
    }

    fun resetApiBaseUrl() {
        setApiBaseUrl(TimeSyncBotApiClient.DEFAULT_BASE_URL)
    }
}
