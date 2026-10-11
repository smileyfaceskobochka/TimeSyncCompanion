package com.m3.widget.glance.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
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
import androidx.glance.layout.fillMaxHeight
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
import com.m3.widget.glance.R
import com.m3.widget.glance.data.GroupedLessonItem
import com.m3.widget.glance.data.ScheduleRepository
import com.m3.widget.glance.data.SubgroupDetail
import com.m3.widget.glance.worker.WorkManagerScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Material 3 Jetpack Glance Curriculum & Schedule Widget.
 *
 * Layout Structure:
 * - Side Tabs: Vertical strip to switch between Student Group and Teacher screens.
 * - Top Tabs: 3 Segmented Pills for days: [ Сегодня | Завтра | Послезавтра ].
 * - Content:
 *     - Combines multiple sub-groups / electives for the same pair into one row (e.g. "x4").
 *     - Interactive expand / collapse drop-down on multi-entry lessons to reveal individual sub-groups and rooms.
 * - Local SQLite Persistence:
 *     - Stores and refreshes a rolling 3-day schedule every day.
 *     - Instantaneous (0ms) offline switching between days with zero UI latency or network flicker.
 * - All icons are official Google Material Symbols (Vector Drawables, NO emojis).
 */
class M3GlanceWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(150.dp, 120.dp), // 2x2 compact
            DpSize(260.dp, 120.dp), // 4x2 standard
            DpSize(260.dp, 260.dp)  // 4x4 multi-pair
        )
    )

    companion object {
        val KEY_SCREEN = stringPreferencesKey("widget_screen") // "STUDENT" or "TEACHER"
        val KEY_DAY_OFFSET = intPreferencesKey("widget_day_offset") // 0 = Today, 1 = Tomorrow, 2 = After tomorrow
        val KEY_GROUP_NAME = stringPreferencesKey("student_group_name")
        val KEY_TEACHER_NAME = stringPreferencesKey("teacher_name")
        val KEY_TEACHER_DEPT = stringPreferencesKey("teacher_dept")
        val KEY_LESSONS_CACHE = stringPreferencesKey("lessons_cache_json")
        val KEY_EXPANDED_LESSONS = stringSetPreferencesKey("expanded_lessons_set")
        val KEY_LAST_SYNC_DATE = stringPreferencesKey("last_sync_date")

        private val json = Json { ignoreUnknownKeys = true }

        /**
         * Load schedule from local SQLite database first (0ms latency, works 100% offline).
         * If missing, fetches 3 days from TimeSyncBot REST API and saves to SQLite.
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

            // 1. Try reading from SQLite cache first
            val cached = repository.getGroupedLessons(screen, targetName, dateStr)
            if (cached != null) {
                return repository.filterLessonsBySubgroup(cached, repository.getActiveSubgroup())
            }

            // 2. Fetch 3-day window from API and persist in SQLite
            repository.fetchAndStoreScheduleFor3Days(screen, targetName, today)

            // 3. Return from SQLite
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
         * Synchronize all placed widgets to a new group/teacher and ensure 3-day schedule is saved in SQLite.
         */
        suspend fun syncWidgetData(
            context: Context,
            targetName: String,
            isTeacher: Boolean
        ) {
            val repository = ScheduleRepository(context)
            val screen = if (isTeacher) "TEACHER" else "STUDENT"
            val today = LocalDate.now()

            // Fetch 3 days from API and store in SQLite
            repository.fetchAndStoreScheduleFor3Days(screen, targetName, today)

            // Ensure daily WorkManager sync is active
            WorkManagerScheduler.scheduleDailySync(context)

            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(M3GlanceWidget::class.java)

            for (glanceId in glanceIds) {
                val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                val dayOffset = (prefs[KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
                val targetDateStr = today.plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
                val lessons = repository.getGroupedLessons(screen, targetName, targetDateStr) ?: emptyList()
                val jsonStr = json.encodeToString(lessons)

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

        // If widget cache is empty or date has advanced to a new day, auto-populate from SQLite or trigger sync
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
                val jsonStr = json.encodeToString(cached)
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
                val teacherDept = currentPrefs[KEY_TEACHER_DEPT] ?: "Кафедра ЭВМ / Центр ИИ"
                val currentRawJson = currentPrefs[KEY_LESSONS_CACHE]
                val expandedSet = currentPrefs[KEY_EXPANDED_LESSONS] ?: emptySet()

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
                    lessons = lessons,
                    expandedSet = expandedSet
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
        lessons: List<GroupedLessonItem>,
        expandedSet: Set<String>
    ) {
        val isTeacherScreen = screen == "TEACHER"

        // Outer Container
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(24.dp)
                .padding(8.dp)
        ) {
            // SIDE TAB: Vertical navigation bar for Student / Teacher screens
            SideNavigationBar(
                isTeacherScreen = isTeacherScreen
            )

            Spacer(modifier = GlanceModifier.width(8.dp))

            // MAIN CONTENT AREA
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
            ) {
                // TOP BAR: 3 Segmented Day Pills [ Сегодня | Завтра | Послезавтра ]
                TopDayTabsBar(
                    dayOffset = dayOffset
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                // HEADER: Title, Subtitle & Refresh
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = if (isTeacherScreen) teacherName else groupName,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = if (isTeacherScreen) teacherDept else "Вятский Государственный Университет",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 9.sp
                            ),
                            maxLines = 1
                        )
                    }

                    // Refresh Button (Forces 3-day SQLite reload from API)
                    Box(
                        modifier = GlanceModifier
                            .background(GlanceTheme.colors.surfaceVariant)
                            .cornerRadius(10.dp)
                            .padding(5.dp)
                            .clickable(actionRunCallback<RefreshWidgetAction>())
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_refresh),
                            contentDescription = "Обновить расписание",
                            modifier = GlanceModifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // SCHEDULE LESSONS LIST
                if (lessons.isEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(GlanceTheme.colors.surfaceVariant)
                            .cornerRadius(14.dp)
                            .padding(10.dp),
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
                            val isExpanded = expandedSet.contains(item.id)
                            LessonRow(
                                item = item,
                                isExpanded = isExpanded
                            )
                            Spacer(modifier = GlanceModifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }

    /**
     * Vertical Side Navigation Bar for switching between Student and Teacher screens.
     */
    @Composable
    private fun SideNavigationBar(
        isTeacherScreen: Boolean
    ) {
        Column(
            modifier = GlanceModifier
                .width(40.dp)
                .fillMaxHeight()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(16.dp)
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Student Tab
            val studentActive = !isTeacherScreen
            Box(
                modifier = GlanceModifier
                    .size(32.dp)
                    .background(
                        if (studentActive) GlanceTheme.colors.primaryContainer
                        else GlanceTheme.colors.surfaceVariant
                    )
                    .cornerRadius(10.dp)
                    .clickable(actionRunCallback<SelectScreenAction>(actionParametersOf(SelectScreenAction.PARAM_SCREEN to "STUDENT"))),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_school),
                    contentDescription = "Группа студентов",
                    modifier = GlanceModifier.size(16.dp)
                )
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            // Teacher Tab
            val teacherActive = isTeacherScreen
            Box(
                modifier = GlanceModifier
                    .size(32.dp)
                    .background(
                        if (teacherActive) GlanceTheme.colors.primaryContainer
                        else GlanceTheme.colors.surfaceVariant
                    )
                    .cornerRadius(10.dp)
                    .clickable(actionRunCallback<SelectScreenAction>(actionParametersOf(SelectScreenAction.PARAM_SCREEN to "TEACHER"))),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_person),
                    contentDescription = "Преподаватель",
                    modifier = GlanceModifier.size(16.dp)
                )
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            // Search Icon on Side Bar (Active when Teacher screen)
            if (isTeacherScreen) {
                Box(
                    modifier = GlanceModifier
                        .size(32.dp)
                        .background(GlanceTheme.colors.secondaryContainer)
                        .cornerRadius(10.dp)
                        .clickable(actionStartActivity<TeacherSearchActivity>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_search),
                        contentDescription = "Поиск преподавателя",
                        modifier = GlanceModifier.size(15.dp)
                    )
                }
            }
        }
    }

    /**
     * Horizontal Top Segmented Pills for Day Switching [ Сегодня | Завтра | Послезавтра ].
     */
    @Composable
    private fun TopDayTabsBar(
        dayOffset: Int
    ) {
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
                        .height(26.dp)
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
     * Combined Lesson Row with support for "xN" badge and collapsible sub-groups drop-down.
     */
    @Composable
    private fun LessonRow(
        item: GroupedLessonItem,
        isExpanded: Boolean
    ) {
        val hasMulti = item.count > 1

        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(12.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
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
                            color = GlanceTheme.colors.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = item.time,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 9.sp
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.width(4.dp))

                // Subject Title & Meta Info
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

                        // Multi-entry Badge (e.g. "x4")
                        if (hasMulti) {
                            Box(
                                modifier = GlanceModifier
                                    .background(GlanceTheme.colors.primaryContainer)
                                    .cornerRadius(6.dp)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "x${item.count}",
                                    style = TextStyle(
                                        color = GlanceTheme.colors.onPrimaryContainer,
                                        fontSize = 9.sp,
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
                                fontSize = 9.sp
                            ),
                            maxLines = 1
                        )
                    }
                }

                // Drop-down Toggle Button for Multiple entries
                if (hasMulti) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(24.dp)
                            .background(GlanceTheme.colors.secondaryContainer)
                            .cornerRadius(6.dp)
                            .clickable(
                                actionRunCallback<ToggleLessonExpandAction>(
                                    actionParametersOf(ToggleLessonExpandAction.PARAM_LESSON_ID to item.id)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(
                                if (isExpanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more
                            ),
                            contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                            modifier = GlanceModifier.size(14.dp)
                        )
                    }
                }
            }

            // Expanded Sub-group details drop-down list
            if (hasMulti && isExpanded) {
                Spacer(modifier = GlanceModifier.height(5.dp))
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(GlanceTheme.colors.surface)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    item.details.forEachIndexed { dIndex, detail ->
                        if (dIndex > 0) {
                            Spacer(modifier = GlanceModifier.height(3.dp))
                        }
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val subLabel = detail.subgroup ?: detail.teacher ?: "Подгруппа"
                            Text(
                                text = subLabel,
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurface,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )

                            detail.location?.let { loc ->
                                Text(
                                    text = loc,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.primary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Action Callback to select a screen directly ("STUDENT" or "TEACHER").
 * Reads instant SQLite cache for 0ms transition.
 */
class SelectScreenAction : ActionCallback {
    companion object {
        val PARAM_SCREEN = ActionParameters.Key<String>("param_screen")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val screen = parameters[PARAM_SCREEN] ?: "STUDENT"
        val repository = ScheduleRepository(context)

        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
        val dayOffset = (prefs[M3GlanceWidget.KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
        val targetName = if (screen == "TEACHER") {
            prefs[M3GlanceWidget.KEY_TEACHER_NAME] ?: "Долженкова М.Л."
        } else {
            prefs[M3GlanceWidget.KEY_GROUP_NAME] ?: "ИВТб-1301-06-00"
        }

        val targetDate = LocalDate.now().plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
        val cachedLessons = repository.getGroupedLessons(screen, targetName, targetDate)

        if (cachedLessons != null) {
            // Instant SQLite switch with subgroup filter!
            val filteredLessons = repository.filterLessonsBySubgroup(cachedLessons, repository.getActiveSubgroup())
            val jsonStr = Json.encodeToString(filteredLessons)
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().apply {
                    this[M3GlanceWidget.KEY_SCREEN] = screen
                    this[M3GlanceWidget.KEY_LESSONS_CACHE] = jsonStr
                }
            }
            M3GlanceWidget().update(context, glanceId)
        } else {
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().apply {
                    this[M3GlanceWidget.KEY_SCREEN] = screen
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
 * Action Callback to select day directly: 0 = Today, 1 = Tomorrow, 2 = After tomorrow.
 * Reads instant SQLite cache for 0ms transition without network delay or wiping cache.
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
            // Instant SQLite switch with subgroup filter!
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
 * Action Callback to toggle expansion state of combined lesson rows.
 */
class ToggleLessonExpandAction : ActionCallback {
    companion object {
        val PARAM_LESSON_ID = ActionParameters.Key<String>("param_lesson_id")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val lessonId = parameters[PARAM_LESSON_ID] ?: return

        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
            p.toMutablePreferences().apply {
                val current = (this[M3GlanceWidget.KEY_EXPANDED_LESSONS] ?: emptySet()).toMutableSet()
                if (current.contains(lessonId)) {
                    current.remove(lessonId)
                } else {
                    current.add(lessonId)
                }
                this[M3GlanceWidget.KEY_EXPANDED_LESSONS] = current
            }
        }
        M3GlanceWidget().update(context, glanceId)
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
 * Helper object to apply selected teacher from TeacherSearchActivity to the widget and SQLite.
 */
object TeacherSearchReceiver {
    fun applySelectedTeacher(
        context: Context,
        teacherName: String,
        glanceIdString: String? = null
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            val repository = ScheduleRepository(context)
            val today = LocalDate.now()
            repository.fetchAndStoreScheduleFor3Days("TEACHER", teacherName, today)

            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(M3GlanceWidget::class.java)

            glanceIds.forEach { glanceId ->
                val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                val dayOffset = (prefs[M3GlanceWidget.KEY_DAY_OFFSET] ?: 0).coerceIn(0, 2)
                val targetDateStr = today.plusDays(dayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
                val lessons = repository.getGroupedLessons("TEACHER", teacherName, targetDateStr) ?: emptyList()
                val jsonStr = Json.encodeToString(lessons)

                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                    p.toMutablePreferences().apply {
                        this[M3GlanceWidget.KEY_SCREEN] = "TEACHER"
                        this[M3GlanceWidget.KEY_TEACHER_NAME] = teacherName
                        this[M3GlanceWidget.KEY_LESSONS_CACHE] = jsonStr
                        this[M3GlanceWidget.KEY_LAST_SYNC_DATE] = today.format(DateTimeFormatter.ISO_DATE)
                    }
                }
                M3GlanceWidget().update(context, glanceId)
            }
        }
    }
}

/**
 * Standard Glance Receiver registered in AndroidManifest.xml.
 * Automatically schedules daily WorkManager recurring sync on widget placement and system update.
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
