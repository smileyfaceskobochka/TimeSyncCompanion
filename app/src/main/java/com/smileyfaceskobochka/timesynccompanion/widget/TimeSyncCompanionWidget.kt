package com.smileyfaceskobochka.timesynccompanion.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.smileyfaceskobochka.timesynccompanion.MainActivity
import com.smileyfaceskobochka.timesynccompanion.R
import com.smileyfaceskobochka.timesynccompanion.data.GroupedLessonItem
import com.smileyfaceskobochka.timesynccompanion.data.ScheduleRepository
import com.smileyfaceskobochka.timesynccompanion.worker.WorkManagerScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class LessonLiveState {
    CURRENT,   // Pair is active right now
    UPCOMING,  // Pair starts soon (within 30 mins)
    FINISHED,  // Pair has ended
    NORMAL     // Future pair
}

/**
 * Material 3 Jetpack Glance Widget — Smooth, glanceable Fast Lookup with Material You dynamic theme.
 *
 * Visual Highlights:
 * - Segmented capsule tab bar with active indicator dot (●) and weekday labels.
 * - Dynamic lesson highlighting: identifies currently ongoing pair (● Сейчас) and upcoming pair.
 * - Instantaneous 0ms switching from local SQLite cache.
 * - One-tap anywhere launches TimeSync Companion for week views, room search, and meetings.
 */
class TimeSyncCompanionWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(140.dp, 110.dp), // 2x2 compact
            DpSize(250.dp, 110.dp), // 4x2 standard
            DpSize(250.dp, 240.dp)  // 4x4 expanded
        )
    )

    companion object {
        val KEY_SCREEN = stringPreferencesKey("widget_screen") // "STUDENT" or "TEACHER"
        val KEY_DAY_OFFSET = intPreferencesKey("widget_day_offset") // 0 = Today, 1 = Tomorrow, 2 = After tomorrow
        val KEY_GROUP_NAME = stringPreferencesKey("student_group_name")
        val KEY_TEACHER_NAME = stringPreferencesKey("teacher_name")
        val KEY_TEACHER_DEPT = stringPreferencesKey("teacher_dept")
        val KEY_LESSONS_CACHE = stringPreferencesKey("lessons_cache_json")
        val KEY_LAST_SYNC_DATE = stringPreferencesKey("last_sync_date")

        private val json = Json { ignoreUnknownKeys = true }

        suspend fun loadSchedule(
            context: Context,
            screen: String,
            dayOffset: Int,
            targetName: String
        ): List<GroupedLessonItem> {
            val repository = ScheduleRepository(context)
            val today = LocalDate.now()
            val targetDate = today.plusDays(dayOffset.toLong())
            val dateStr = targetDate.format(DateTimeFormatter.ISO_DATE)

            val cached = repository.getGroupedLessons(screen, targetName, dateStr)
            if (cached != null) {
                return repository.applyScheduleFilters(cached, screen)
            }

            repository.fetchAndStoreScheduleFor3Days(screen, targetName, today)
            val fresh = repository.getGroupedLessons(screen, targetName, dateStr) ?: emptyList()
            return repository.applyScheduleFilters(fresh, screen)
        }

        suspend fun refreshCurrentWidget(
            context: Context,
            glanceId: GlanceId,
            forceNetworkSync: Boolean = true
        ) {
            val repository = ScheduleRepository(context)
            val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
            val screen = prefs[KEY_SCREEN] ?: "STUDENT"
            val dayOffset = (prefs[KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
            val targetName = if (screen == "TEACHER") {
                prefs[KEY_TEACHER_NAME] ?: "Долженкова М.Л."
            } else {
                prefs[KEY_GROUP_NAME] ?: repository.getDefaultGroup()
            }

            val today = LocalDate.now()
            if (forceNetworkSync) {
                repository.fetchAndStoreScheduleFor3Days(screen, targetName, today)
            }

            val targetDateStr = today.plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
            val lessons = repository.getGroupedLessons(screen, targetName, targetDateStr) ?: emptyList()
            val filteredLessons = repository.applyScheduleFilters(lessons, screen)
            val jsonStr = json.encodeToString(filteredLessons)

            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().apply {
                    this[KEY_LESSONS_CACHE] = jsonStr
                    this[KEY_LAST_SYNC_DATE] = today.format(DateTimeFormatter.ISO_DATE)
                }
            }
            TimeSyncCompanionWidget().update(context, glanceId)
        }

        suspend fun syncWidgetData(
            context: Context,
            targetName: String,
            isTeacher: Boolean
        ) {
            val repository = ScheduleRepository(context)
            val screen = if (isTeacher) "TEACHER" else "STUDENT"
            val today = LocalDate.now()

            repository.fetchAndStoreScheduleFor3Days(screen, targetName, today)
            WorkManagerScheduler.scheduleDailySync(context)

            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(TimeSyncCompanionWidget::class.java)

            for (glanceId in glanceIds) {
                val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                val dayOffset = (prefs[KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
                val targetDateStr = today.plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
                val lessons = repository.getGroupedLessons(screen, targetName, targetDateStr) ?: emptyList()
                val filteredLessons = repository.applyScheduleFilters(lessons, screen)
                val jsonStr = json.encodeToString(filteredLessons)

                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                    p.toMutablePreferences().apply {
                        if (isTeacher) {
                            this[KEY_SCREEN] = "TEACHER"
                            this[KEY_TEACHER_NAME] = targetName
                        } else {
                            this[KEY_SCREEN] = "STUDENT"
                            this[KEY_GROUP_NAME] = targetName
                        }
                        this[KEY_LESSONS_CACHE] = jsonStr
                        this[KEY_LAST_SYNC_DATE] = today.format(DateTimeFormatter.ISO_DATE)
                    }
                }
                TimeSyncCompanionWidget().update(context, glanceId)
            }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val rawJson = prefs[KEY_LESSONS_CACHE]
        val lastSyncDate = prefs[KEY_LAST_SYNC_DATE]
        val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE)

        if (rawJson.isNullOrBlank() || lastSyncDate != todayStr) {
            val screen = prefs[KEY_SCREEN] ?: "STUDENT"
            val dayOffset = (prefs[KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
            val repository = ScheduleRepository(context)
            val targetName = if (screen == "TEACHER") {
                prefs[KEY_TEACHER_NAME] ?: "Долженкова М.Л."
            } else {
                prefs[KEY_GROUP_NAME] ?: repository.getDefaultGroup()
            }
            val targetDate = LocalDate.now().plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
            val cached = repository.getGroupedLessons(screen, targetName, targetDate)

            if (cached != null) {
                val filtered = repository.applyScheduleFilters(cached, screen)
                val jsonStr = json.encodeToString(filtered)
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { p ->
                    p.toMutablePreferences().apply {
                        this[KEY_LESSONS_CACHE] = jsonStr
                        this[KEY_LAST_SYNC_DATE] = todayStr
                    }
                }
            } else {
                CoroutineScope(Dispatchers.IO).launch {
                    refreshCurrentWidget(context, id, forceNetworkSync = true)
                }
            }
        }

        provideContent {
            GlanceTheme {
                val currentPrefs = currentState<Preferences>()
                val screen = currentPrefs[KEY_SCREEN] ?: "STUDENT"
                val dayOffset = (currentPrefs[KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
                val groupName = currentPrefs[KEY_GROUP_NAME] ?: "ИВТб-3301-05-00"
                val teacherName = currentPrefs[KEY_TEACHER_NAME] ?: "Долженкова М.Л."
                val teacherDept = currentPrefs[KEY_TEACHER_DEPT] ?: "ВятГУ"
                val currentRawJson = currentPrefs[KEY_LESSONS_CACHE]

                val lessons = try {
                    if (!currentRawJson.isNullOrBlank()) {
                        json.decodeFromString<List<GroupedLessonItem>>(currentRawJson)
                    } else emptyList()
                } catch (e: Exception) {
                    emptyList()
                }

                WidgetMainView(
                    context = context,
                    screen = screen,
                    dayOffset = dayOffset,
                    groupName = groupName,
                    teacherName = teacherName,
                    teacherDept = teacherDept,
                    lessons = lessons
                )
            }
        }
    }

    @Composable
    private fun WidgetMainView(
        context: Context,
        screen: String,
        dayOffset: Int,
        groupName: String,
        teacherName: String,
        teacherDept: String,
        lessons: List<GroupedLessonItem>
    ) {
        val isTeacherScreen = screen == "TEACHER"
        val displayName = if (isTeacherScreen) teacherName else groupName
        val today = LocalDate.now()
        val targetDate = today.plusDays(dayOffset.toLong())
        val dateSubStr = formatHeaderDate(targetDate)

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(24.dp)
                .padding(10.dp)
        ) {
            // HEADER: Target title and fast refresh button
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity<MainActivity>())
                ) {
                    Text(
                        text = displayName,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = dateSubStr,
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.width(6.dp))

                // Fast refresh button
                Box(
                    modifier = GlanceModifier
                        .background(GlanceTheme.colors.surfaceVariant)
                        .cornerRadius(10.dp)
                        .padding(5.dp)
                        .clickable(actionRunCallback<RefreshWidgetAction>())
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_refresh),
                        contentDescription = "Обновить",
                        modifier = GlanceModifier.size(13.dp)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            // TOP DAY PILLS [ Сегодня | Завтра | Послезавтра ]
            TopDayTabsBar(
                dayOffset = dayOffset,
                today = today
            )

            Spacer(modifier = GlanceModifier.height(6.dp))

            // LESSONS LIST
            if (lessons.isEmpty()) {
                // Nothing is hidden anymore (tracking = pinning), so an empty list is a free day
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(GlanceTheme.colors.surfaceVariant)
                        .cornerRadius(14.dp)
                        .padding(10.dp)
                        .clickable(actionStartActivity<MainActivity>()),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "🎉 Занятий нет",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Свободный день",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 9.sp
                            )
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                ) {
                    items(lessons) { item ->
                        val liveState = if (dayOffset == 0) computeLiveLessonState(item.time) else LessonLiveState.NORMAL
                        LessonRow(item = item, liveState = liveState)
                        Spacer(modifier = GlanceModifier.height(3.dp))
                    }
                }
            }
        }
    }

    /**
     * Segmented capsule tab bar with smooth active pill indicator dot (●) and weekday info.
     */
    @Composable
    private fun TopDayTabsBar(dayOffset: Int, today: LocalDate) {
        val tabConfigs = listOf(
            0 to ("Сегодня" to getShortWeekday(today)),
            1 to ("Завтра" to getShortWeekday(today.plusDays(1))),
            2 to ("Послезавтра" to getShortWeekday(today.plusDays(2)))
        )

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(14.dp)
                .padding(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabConfigs.forEach { (index, pair) ->
                val (title, weekday) = pair
                val isSelected = (dayOffset == index)

                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(26.dp)
                        .background(
                            if (isSelected) GlanceTheme.colors.primary
                            else GlanceTheme.colors.surfaceVariant
                        )
                        .cornerRadius(12.dp)
                        .clickable(actionRunCallback<SelectDayAction>(actionParametersOf(SelectDayAction.PARAM_DAY to index))),
                    contentAlignment = Alignment.Center
                ) {
                    val labelText = if (isSelected) "● $title" else "$title • $weekday"
                    Text(
                        text = labelText,
                        style = TextStyle(
                            color = if (isSelected) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 9.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }

    /**
     * Clean, glanceable Lesson Row with live state highlighting (● Сейчас / ⏰ Скоро).
     */
    @Composable
    private fun LessonRow(item: GroupedLessonItem, liveState: LessonLiveState) {
        val rowBackground = when (liveState) {
            LessonLiveState.CURRENT -> GlanceTheme.colors.primaryContainer
            LessonLiveState.UPCOMING -> GlanceTheme.colors.secondaryContainer
            else -> GlanceTheme.colors.surfaceVariant
        }

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(rowBackground)
                .cornerRadius(10.dp)
                .padding(horizontal = 7.dp, vertical = 5.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pair Number & Time
            Column(
                modifier = GlanceModifier.width(52.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "${item.pairNumber ?: 1} пара",
                    style = TextStyle(
                        color = if (liveState == LessonLiveState.CURRENT) GlanceTheme.colors.primary else GlanceTheme.colors.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = item.time,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 8.sp
                    )
                )
            }

            Spacer(modifier = GlanceModifier.width(5.dp))

            // Subject & Room/Teacher Info
            Column(modifier = GlanceModifier.defaultWeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.subject,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )

                    // Live pulse badge (Currently active or soon)
                    when (liveState) {
                        LessonLiveState.CURRENT -> {
                            Box(
                                modifier = GlanceModifier
                                    .background(GlanceTheme.colors.primary)
                                    .cornerRadius(4.dp)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "● Сейчас",
                                    style = TextStyle(
                                        color = GlanceTheme.colors.onPrimary,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                        LessonLiveState.UPCOMING -> {
                            Box(
                                modifier = GlanceModifier
                                    .background(GlanceTheme.colors.secondary)
                                    .cornerRadius(4.dp)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "⏰ Скоро",
                                    style = TextStyle(
                                        color = GlanceTheme.colors.onSecondary,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                        else -> {
                            if (item.count > 1) {
                                Box(
                                    modifier = GlanceModifier
                                        .background(GlanceTheme.colors.primaryContainer)
                                        .cornerRadius(4.dp)
                                        .padding(horizontal = 3.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "x${item.count}",
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onPrimaryContainer,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                val metaList = listOfNotNull(
                    item.classType,
                    item.location?.let { "ауд. $it" },
                    item.secondaryInfo
                )
                if (metaList.isNotEmpty()) {
                    Text(
                        text = metaList.joinToString(" • "),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 8.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Calculates whether this lesson is running right now or starts soon.
 */
private fun computeLiveLessonState(timeStr: String): LessonLiveState {
    return try {
        val now = LocalTime.now()
        val parts = timeStr.split("-")
        if (parts.size == 2) {
            val start = LocalTime.parse(parts[0].trim(), DateTimeFormatter.ofPattern("HH:mm"))
            val end = LocalTime.parse(parts[1].trim(), DateTimeFormatter.ofPattern("HH:mm"))
            when {
                !now.isBefore(start) && !now.isAfter(end) -> LessonLiveState.CURRENT
                now.isBefore(start) && now.isAfter(start.minusMinutes(30)) -> LessonLiveState.UPCOMING
                now.isAfter(end) -> LessonLiveState.FINISHED
                else -> LessonLiveState.NORMAL
            }
        } else {
            LessonLiveState.NORMAL
        }
    } catch (e: Exception) {
        LessonLiveState.NORMAL
    }
}

private fun getShortWeekday(date: LocalDate): String {
    return when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "Пн"
        DayOfWeek.TUESDAY -> "Вт"
        DayOfWeek.WEDNESDAY -> "Ср"
        DayOfWeek.THURSDAY -> "Чт"
        DayOfWeek.FRIDAY -> "Пт"
        DayOfWeek.SATURDAY -> "Сб"
        DayOfWeek.SUNDAY -> "Вс"
        null -> ""
    }
}

private fun formatHeaderDate(date: LocalDate): String {
    val formatter = DateTimeFormatter.ofPattern("dd MMMM")
    val weekday = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "Понедельник"
        DayOfWeek.TUESDAY -> "Вторник"
        DayOfWeek.WEDNESDAY -> "Среда"
        DayOfWeek.THURSDAY -> "Четверг"
        DayOfWeek.FRIDAY -> "Пятница"
        DayOfWeek.SATURDAY -> "Суббота"
        DayOfWeek.SUNDAY -> "Воскресенье"
        null -> ""
    }
    return "$weekday • ${date.format(formatter)}"
}

/**
 * Action Callback to select day directly: 0 = Today, 1 = Tomorrow, 2 = After tomorrow.
 * Reads instant SQLite cache for 0ms transition.
 */
class SelectDayAction : ActionCallback {
    companion object {
        val PARAM_DAY = ActionParameters.Key<Int>("param_day")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val day = parameters[PARAM_DAY] ?: 0
        val repository = ScheduleRepository(context)

        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
        val screen = prefs[TimeSyncCompanionWidget.KEY_SCREEN] ?: "STUDENT"
        val targetName = if (screen == "TEACHER") {
            prefs[TimeSyncCompanionWidget.KEY_TEACHER_NAME] ?: "Долженкова М.Л."
        } else {
            prefs[TimeSyncCompanionWidget.KEY_GROUP_NAME] ?: repository.getDefaultGroup()
        }

        val targetDate = LocalDate.now().plusDays(day.toLong()).format(DateTimeFormatter.ISO_DATE)
        val cachedLessons = repository.getGroupedLessons(screen, targetName, targetDate)

        if (cachedLessons != null) {
            val filteredLessons = repository.applyScheduleFilters(cachedLessons, screen)
            val jsonStr = Json.encodeToString(filteredLessons)
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().apply {
                    this[TimeSyncCompanionWidget.KEY_DAY_OFFSET] = day
                    this[TimeSyncCompanionWidget.KEY_LESSONS_CACHE] = jsonStr
                }
            }
            TimeSyncCompanionWidget().update(context, glanceId)
        } else {
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().apply {
                    this[TimeSyncCompanionWidget.KEY_DAY_OFFSET] = day
                }
            }
            TimeSyncCompanionWidget().update(context, glanceId)
            CoroutineScope(Dispatchers.IO).launch {
                TimeSyncCompanionWidget.refreshCurrentWidget(context, glanceId, forceNetworkSync = true)
            }
        }
    }
}

/**
 * Action Callback to refresh widget data from the REST API into SQLite.
 */
class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            TimeSyncCompanionWidget.refreshCurrentWidget(context, glanceId, forceNetworkSync = true)
        }
    }
}

/**
 * Standard Glance Receiver registered in AndroidManifest.xml.
 */
class TimeSyncCompanionWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TimeSyncCompanionWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WorkManagerScheduler.scheduleDailySync(context)
        WorkManagerScheduler.triggerImmediateSync(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WorkManagerScheduler.scheduleDailySync(context)
    }
}
