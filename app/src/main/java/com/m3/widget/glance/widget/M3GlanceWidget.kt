package com.m3.widget.glance.widget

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
import com.m3.widget.glance.MainActivity
import com.m3.widget.glance.R
import com.m3.widget.glance.data.GroupedLessonItem
import com.m3.widget.glance.data.ScheduleRepository
import com.m3.widget.glance.worker.WorkManagerScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Material 3 Jetpack Glance Widget — Dedicated for FAST LOOKUP on Android Home Screen.
 *
 * Characteristics:
 * - Minimal, glanceable layout: no heavy sidebars, no multi-level accordions.
 * - Shows current group/teacher, quick day switcher [ Сегодня | Завтра | Послезавтра ].
 * - Clear, readable lesson items (Pair, Time, Subject, Room, Teacher).
 * - Instant 0ms switching from local SQLite cache.
 * - Single-tap anywhere opens TimeSync Companion app for deep features (Week view, Occupancy, Meetings).
 */
class M3GlanceWidget : GlanceAppWidget() {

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

        /**
         * Load schedule from local SQLite database first (0ms latency, works offline).
         */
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
                return repository.filterLessonsBySubgroup(cached, repository.getActiveSubgroup())
            }

            repository.fetchAndStoreScheduleFor3Days(screen, targetName, today)
            val fresh = repository.getGroupedLessons(screen, targetName, dateStr) ?: emptyList()
            return repository.filterLessonsBySubgroup(fresh, repository.getActiveSubgroup())
        }

        /**
         * Refresh widget schedule from SQLite and optionally fetch fresh data from API.
         */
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
                prefs[KEY_GROUP_NAME] ?: "ИВТб-1301-06-00"
            }

            val today = LocalDate.now()
            if (forceNetworkSync) {
                repository.fetchAndStoreScheduleFor3Days(screen, targetName, today)
            }

            val targetDateStr = today.plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
            val lessons = repository.getGroupedLessons(screen, targetName, targetDateStr) ?: emptyList()
            val filteredLessons = repository.filterLessonsBySubgroup(lessons, repository.getActiveSubgroup())
            val jsonStr = json.encodeToString(filteredLessons)

            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().apply {
                    this[KEY_LESSONS_CACHE] = jsonStr
                    this[KEY_LAST_SYNC_DATE] = today.format(DateTimeFormatter.ISO_DATE)
                }
            }
            M3GlanceWidget().update(context, glanceId)
        }

        /**
         * Synchronize placed widgets to group/teacher target.
         */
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
            val glanceIds = manager.getGlanceIds(M3GlanceWidget::class.java)

            for (glanceId in glanceIds) {
                val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                val dayOffset = (prefs[KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
                val targetDateStr = today.plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
                val lessons = repository.getGroupedLessons(screen, targetName, targetDateStr) ?: emptyList()
                val filteredLessons = repository.filterLessonsBySubgroup(lessons, repository.getActiveSubgroup())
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
                M3GlanceWidget().update(context, glanceId)
            }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val rawJson = prefs[KEY_LESSONS_CACHE]
        val lastSyncDate = prefs[KEY_LAST_SYNC_DATE]
        val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE)

        // Auto-refresh when day rolls over
        if (rawJson.isNullOrBlank() || lastSyncDate != todayStr) {
            val screen = prefs[KEY_SCREEN] ?: "STUDENT"
            val dayOffset = (prefs[KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
            val targetName = if (screen == "TEACHER") {
                prefs[KEY_TEACHER_NAME] ?: "Долженкова М.Л."
            } else {
                prefs[KEY_GROUP_NAME] ?: "ИВТб-1301-06-00"
            }
            val repository = ScheduleRepository(context)
            val targetDate = LocalDate.now().plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
            val cached = repository.getGroupedLessons(screen, targetName, targetDate)

            if (cached != null) {
                val filtered = repository.filterLessonsBySubgroup(cached, repository.getActiveSubgroup())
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
                val groupName = currentPrefs[KEY_GROUP_NAME] ?: "ИВТб-1301-06-00"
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
        val subtitle = if (isTeacherScreen) (teacherDept.ifBlank { "Преподаватель" }) else "Вятский Государственный Университет"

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
                        text = subtitle,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 9.sp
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
            TopDayTabsBar(dayOffset = dayOffset)

            Spacer(modifier = GlanceModifier.height(6.dp))

            // LESSONS LIST
            if (lessons.isEmpty()) {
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
                            text = "Занятий нет",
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
                        LessonRow(item = item)
                        Spacer(modifier = GlanceModifier.height(3.dp))
                    }
                }
            }
        }
    }

    /**
     * Horizontal Top Segmented Pills for Day Switching [ Сегодня | Завтра | Послезавтра ].
     */
    @Composable
    private fun TopDayTabsBar(dayOffset: Int) {
        val days = listOf("Сегодня", "Завтра", "Послезавтра")

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(12.dp)
                .padding(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            days.forEachIndexed { index, label ->
                val isSelected = (dayOffset == index)
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(24.dp)
                        .background(
                            if (isSelected) GlanceTheme.colors.primary
                            else GlanceTheme.colors.surfaceVariant
                        )
                        .cornerRadius(10.dp)
                        .clickable(actionRunCallback<SelectDayAction>(actionParametersOf(SelectDayAction.PARAM_DAY to index))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = TextStyle(
                            color = if (isSelected) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }

    /**
     * Clean, glanceable Lesson Row designed for fast home screen lookup.
     */
    @Composable
    private fun LessonRow(item: GroupedLessonItem) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(10.dp)
                .padding(horizontal = 7.dp, vertical = 5.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pair Number & Time
            Column(
                modifier = GlanceModifier.width(50.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "${item.pairNumber ?: 1} пара",
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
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

                    if (item.count > 1) {
                        Box(
                            modifier = GlanceModifier
                                .background(GlanceTheme.colors.primaryContainer)
                                .cornerRadius(5.dp)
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
        val screen = prefs[M3GlanceWidget.KEY_SCREEN] ?: "STUDENT"
        val targetName = if (screen == "TEACHER") {
            prefs[M3GlanceWidget.KEY_TEACHER_NAME] ?: "Долженкова М.Л."
        } else {
            prefs[M3GlanceWidget.KEY_GROUP_NAME] ?: "ИВТб-1301-06-00"
        }

        val targetDate = LocalDate.now().plusDays(day.toLong()).format(DateTimeFormatter.ISO_DATE)
        val cachedLessons = repository.getGroupedLessons(screen, targetName, targetDate)

        if (cachedLessons != null) {
            val filteredLessons = repository.filterLessonsBySubgroup(cachedLessons, repository.getActiveSubgroup())
            val jsonStr = Json.encodeToString(filteredLessons)
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().apply {
                    this[M3GlanceWidget.KEY_DAY_OFFSET] = day
                    this[M3GlanceWidget.KEY_LESSONS_CACHE] = jsonStr
                }
            }
            M3GlanceWidget().update(context, glanceId)
        } else {
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().apply {
                    this[M3GlanceWidget.KEY_DAY_OFFSET] = day
                }
            }
            M3GlanceWidget().update(context, glanceId)
            CoroutineScope(Dispatchers.IO).launch {
                M3GlanceWidget.refreshCurrentWidget(context, glanceId, forceNetworkSync = true)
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
            M3GlanceWidget.refreshCurrentWidget(context, glanceId, forceNetworkSync = true)
        }
    }
}

/**
 * Standard Glance Receiver registered in AndroidManifest.xml.
 */
class M3GlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = M3GlanceWidget()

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
