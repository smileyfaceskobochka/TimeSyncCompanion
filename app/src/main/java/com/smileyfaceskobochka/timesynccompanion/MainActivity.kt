package com.smileyfaceskobochka.timesynccompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smileyfaceskobochka.timesynccompanion.data.CalendarEventReader
import com.smileyfaceskobochka.timesynccompanion.data.FavoriteItem
import com.smileyfaceskobochka.timesynccompanion.data.FreeRoomsResponse
import com.smileyfaceskobochka.timesynccompanion.data.GroupedLessonItem
import com.smileyfaceskobochka.timesynccompanion.data.HealthResponse
import com.smileyfaceskobochka.timesynccompanion.data.NoteItem
import com.smileyfaceskobochka.timesynccompanion.data.ReleaseNotes
import com.smileyfaceskobochka.timesynccompanion.data.ScheduleRepository
import com.smileyfaceskobochka.timesynccompanion.data.TimeSyncBotApiClient
import com.smileyfaceskobochka.timesynccompanion.notification.ScheduleNotificationManager
import com.smileyfaceskobochka.timesynccompanion.notification.NoteAlarmScheduler
import com.smileyfaceskobochka.timesynccompanion.notification.DigestAlarmScheduler
import com.smileyfaceskobochka.timesynccompanion.ui.theme.TimeSyncTheme
import com.smileyfaceskobochka.timesynccompanion.widget.TimeSyncCompanionWidget
import com.smileyfaceskobochka.timesynccompanion.worker.WorkManagerScheduler
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.rememberTimePickerState
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.smileyfaceskobochka.timesynccompanion.notification.LessonAlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.TextButton
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ScheduleNotificationManager.initChannels(applicationContext)
        // Re-arm exact alarms on app open (covers missed BOOT_COMPLETED edge cases,
        // restored backups, or updates that wiped pending registrations)
        lifecycleScope.launch(Dispatchers.IO) {
            NoteAlarmScheduler.scheduleAll(applicationContext)
            DigestAlarmScheduler.schedule(applicationContext)
        }
        setContent {
            TimeSyncCompanionApp()
        }
    }
}

enum class NavigationScreen(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    SCHEDULE("Расписание", Icons.Default.CalendarMonth),
    OCCUPANCY("Аудитории", Icons.Default.MeetingRoom),
    MEETINGS("Встречи", Icons.Default.Groups),
    NOTES("Заметки", Icons.Default.EditNote),
    SETTINGS("Настройки", Icons.Default.Settings)
}

@Composable
fun TimeSyncCompanionApp() {
    val context = LocalContext.current
    val repository = remember { ScheduleRepository(context) }

    // Persistent theme preferences (wallpaper dynamic colors & light/dark modes)
    var themeMode by remember { mutableStateOf(repository.getThemeMode()) }
    var dynamicColor by remember { mutableStateOf(repository.getDynamicColor()) }

    // Persistent selection: NEVER revert selected group/teacher on tab switch or app reload
    var isTeacher by remember { mutableStateOf(repository.getIsTeacherMode()) }
    var targetQuery by remember { mutableStateOf(repository.getSelectedQuery()) }

    var currentScreen by remember { mutableStateOf(NavigationScreen.SCHEDULE) }

    // One-time "Что нового" after an update: shown only when the version changed
    // and the short changelog has a section for it.
    val releasePrefs = remember { context.getSharedPreferences(RELEASE_PREFS, Context.MODE_PRIVATE) }
    var whatsNewText by remember { mutableStateOf<String?>(null) }

    fun dismissWhatsNew() {
        releasePrefs.edit().putString(KEY_LAST_SEEN_VERSION, AppVersion.name).apply()
        whatsNewText = null
    }

    LaunchedEffect(Unit) {
        val lastSeen = releasePrefs.getString(KEY_LAST_SEEN_VERSION, null)
        if (ReleaseNotes.shouldShow(lastSeen, AppVersion.name)) {
            val markdown = runCatching {
                context.assets.open(SHORT_CHANGELOG_ASSET).bufferedReader().use { it.readText() }
            }.getOrDefault("")
            val section = ReleaseNotes.parseSection(markdown, AppVersion.name)
            if (section.isNotEmpty()) {
                whatsNewText = section
            }
        }
    }

    TimeSyncTheme(
        themeMode = themeMode,
        dynamicColor = dynamicColor
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                NavigationBar {
                    NavigationScreen.entries.forEach { screen ->
                        NavigationBarItem(
                            selected = currentScreen == screen,
                            onClick = { currentScreen = screen },
                            icon = { Icon(screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (currentScreen) {
                    NavigationScreen.SCHEDULE -> ScheduleScreen(
                        repository = repository,
                        isTeacher = isTeacher,
                        onIsTeacherChange = { newTeacherMode ->
                            isTeacher = newTeacherMode
                            repository.setIsTeacherMode(newTeacherMode)
                        },
                        targetQuery = targetQuery,
                        onTargetQueryChange = { newQuery ->
                            targetQuery = newQuery
                            repository.setSelectedQuery(newQuery)
                        }
                    )
                    NavigationScreen.OCCUPANCY -> OccupancyScreen()
                    NavigationScreen.MEETINGS -> MeetingsScreen(repository = repository)
                    NavigationScreen.NOTES -> NotesScreen(repository = repository)
                    NavigationScreen.SETTINGS -> SettingsScreen(
                        repository = repository,
                        themeMode = themeMode,
                        onThemeModeChange = { newMode ->
                            themeMode = newMode
                            repository.setThemeMode(newMode)
                        },
                        dynamicColor = dynamicColor,
                        onDynamicColorChange = { newDynamic ->
                            dynamicColor = newDynamic
                            repository.setDynamicColor(newDynamic)
                        },
                        onDefaultGroupChange = { newGroup ->
                            if (!isTeacher) {
                                targetQuery = newGroup
                            }
                        }
                    )
                }
            }
        }

        val notes = whatsNewText
        if (notes != null) {
            AlertDialog(
                onDismissRequest = { dismissWhatsNew() },
                title = { Text("Что нового") },
                text = { Text(notes) },
                confirmButton = {
                    TextButton(onClick = { dismissWhatsNew() }) {
                        Text("Закрыть")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(AppVersion.CHANGELOG_URL))
                                )
                            }
                            dismissWhatsNew()
                        }
                    ) {
                        Text("Полный список")
                    }
                }
            )
        }
    }
}

private const val RELEASE_PREFS = "release_notes"
private const val KEY_LAST_SEEN_VERSION = "last_seen_version"
private const val SHORT_CHANGELOG_ASSET = "CHANGELOG_SHORT.md"

data class CurrentLessonStatus(
    val isOngoing: Boolean = false,
    val isBreak: Boolean = false,
    val isAllFinished: Boolean = false,
    val isNoLessons: Boolean = false,
    val activeLesson: GroupedLessonItem? = null,
    val nextLesson: GroupedLessonItem? = null,
    val minutesLeft: Long = 0,
    val minutesUntilNext: Long = 0,
    val progressPercent: Float = 0f
)

fun calculateCurrentLessonStatus(lessons: List<GroupedLessonItem>): CurrentLessonStatus {
    if (lessons.isEmpty()) return CurrentLessonStatus(isNoLessons = true)

    val now = LocalTime.now()

    fun parseStartAndEnd(lesson: GroupedLessonItem): Pair<LocalTime, LocalTime>? {
        val parts = lesson.time.split("-", "—")
        if (parts.size == 2) {
            val s = parts[0].trim().split(":")
            val e = parts[1].trim().split(":")
            if (s.size == 2 && e.size == 2) {
                val sh = s[0].toIntOrNull()
                val sm = s[1].toIntOrNull()
                val eh = e[0].toIntOrNull()
                val em = e[1].toIntOrNull()
                if (sh != null && sm != null && eh != null && em != null) {
                    return LocalTime.of(sh, sm) to LocalTime.of(eh, em)
                }
            }
        }
        val pairNum = lesson.pairNumber ?: 1
        return when (pairNum) {
            1 -> LocalTime.of(8, 20) to LocalTime.of(9, 50)
            2 -> LocalTime.of(10, 5) to LocalTime.of(11, 35)
            3 -> LocalTime.of(11, 45) to LocalTime.of(13, 15)
            4 -> LocalTime.of(14, 0) to LocalTime.of(15, 30)
            5 -> LocalTime.of(15, 45) to LocalTime.of(17, 15)
            6 -> LocalTime.of(17, 20) to LocalTime.of(18, 50)
            7 -> LocalTime.of(18, 55) to LocalTime.of(20, 25)
            8 -> LocalTime.of(20, 30) to LocalTime.of(22, 0)
            else -> null
        }
    }

    val timedLessons = lessons.mapNotNull { l ->
        val pairTimes = parseStartAndEnd(l)
        if (pairTimes != null) Triple(l, pairTimes.first, pairTimes.second) else null
    }.sortedBy { it.second }

    if (timedLessons.isEmpty()) return CurrentLessonStatus(isNoLessons = true)

    for ((lesson, start, end) in timedLessons) {
        if (!now.isBefore(start) && now.isBefore(end)) {
            val totalMins = ChronoUnit.MINUTES.between(start, end).coerceAtLeast(1)
            val passedMins = ChronoUnit.MINUTES.between(start, now).coerceAtLeast(0)
            val leftMins = ChronoUnit.MINUTES.between(now, end).coerceAtLeast(0)
            val prog = (passedMins.toFloat() / totalMins.toFloat()).coerceIn(0f, 1f)
            return CurrentLessonStatus(
                isOngoing = true,
                activeLesson = lesson,
                minutesLeft = leftMins,
                progressPercent = prog
            )
        }
    }

    val nextItem = timedLessons.firstOrNull { (_, start, _) -> now.isBefore(start) }
    if (nextItem != null) {
        val (lesson, start, _) = nextItem
        val untilMins = ChronoUnit.MINUTES.between(now, start).coerceAtLeast(0)
        return CurrentLessonStatus(
            isBreak = true,
            nextLesson = lesson,
            minutesUntilNext = untilMins
        )
    }

    return CurrentLessonStatus(isAllFinished = true)
}

@Composable
fun HeroStatusCard(status: CurrentLessonStatus) {
    if (status.isNoLessons) return

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = when {
                status.isOngoing -> MaterialTheme.colorScheme.primaryContainer
                status.isBreak -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            when {
                status.isOngoing && status.activeLesson != null -> {
                    val lesson = status.activeLesson
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp).padding(end = 4.dp)
                        )
                        Text(
                            text = "СЕЙЧАС ИДЁТ: ${lesson.pairNumber ?: 1} ПАРА",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "Осталось ${status.minutesLeft} мин",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = lesson.subject,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val locInfo = listOfNotNull(
                        lesson.location?.let { "ауд. $it" },
                        lesson.classType,
                        lesson.secondaryInfo
                    ).joinToString(" • ")
                    if (locInfo.isNotBlank()) {
                        Text(
                            text = locInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { status.progressPercent },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                    )
                }
                status.isBreak && status.nextLesson != null -> {
                    val lesson = status.nextLesson
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.HourglassEmpty,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp).padding(end = 4.dp)
                        )
                        Text(
                            text = "ПЕРЕРЫВ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "До пары ${status.minutesUntilNext} мин",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Следующая: ${lesson.pairNumber ?: 1} пара • ${lesson.subject}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val meta = listOfNotNull(
                        lesson.time.split("-", "—").firstOrNull()?.trim()?.let { "Начало в $it" },
                        lesson.location?.let { "ауд. $it" }
                    ).joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                status.isAllFinished -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp).padding(end = 6.dp)
                        )
                        Text(
                            text = "Все пары на сегодня завершились 🎉",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Отдыхайте или готовьтесь к завтрашнему дню!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Main Schedule Screen with 3-Day, Week, and Next-Week navigation, Favorites, Subgroups, and Collapsible Cards.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(
    repository: ScheduleRepository,
    isTeacher: Boolean,
    onIsTeacherChange: (Boolean) -> Unit,
    targetQuery: String,
    onTargetQueryChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var lastStudentGroup by remember { mutableStateOf(if (!isTeacher) targetQuery else repository.getDefaultGroup()) }
    var lastTeacherName by remember { mutableStateOf(if (isTeacher) targetQuery else "Долженкова М.Л.") }

    var selectedPeriodMode by remember { mutableIntStateOf(repository.getDefaultPeriodMode()) }
    var selectedDayOffset by remember { mutableIntStateOf(0) } // 0 = Сегодня, 1 = Завтра, 2 = Послезавтра
    var selectedSubgroup by remember { mutableIntStateOf(repository.getActiveSubgroup()) }

    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isStatusError by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf<List<FavoriteItem>>(emptyList()) }
    var isFavoriteTarget by remember { mutableStateOf(false) }
    var searchSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    // Schedule Cache: Map<DateStr, List<GroupedLessonItem>>
    var scheduleMap by remember { mutableStateOf<Map<String, List<GroupedLessonItem>>>(emptyMap()) }
    var expandedDaySet by remember { mutableStateOf<Set<String>>(emptySet()) }
    var expandedLessonSet by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Tracked (favourite) subjects — drive the range schedule filter everywhere
    var trackedSubjectsState by remember { mutableStateOf(repository.getTrackedSubjects().toSet()) }

    fun toggleTrackedSubject(subject: String) {
        repository.toggleTrackedSubject(subject)
        trackedSubjectsState = repository.getTrackedSubjects().toSet()
        // Widget view is derived from the same filter on every refresh; nudge it
        scope.launch {
            if (!isTeacher) {
                TimeSyncCompanionWidget.syncWidgetData(context, targetQuery.trim(), isTeacher)
            }
        }
    }

    fun refreshFavorites() {
        favorites = repository.getFavorites()
        val screen = if (isTeacher) "TEACHER" else "STUDENT"
        isFavoriteTarget = repository.isFavorite(screen, targetQuery.trim())
    }

    fun loadScheduleFromLocalOrApi(forceFetch: Boolean = false) {
        scope.launch {
            isLoading = true
            val screen = if (isTeacher) "TEACHER" else "STUDENT"
            val cleanTarget = targetQuery.trim()
            val target = repository.resolveCanonicalTarget(screen, cleanTarget)
            if (target != cleanTarget && target.equals(cleanTarget, ignoreCase = true)) {
                onTargetQueryChange(target)
                if (isTeacher) lastTeacherName = target else lastStudentGroup = target
            }

            try {
                if (selectedPeriodMode == 0) {
                    val today = LocalDate.now()
                    if (forceFetch) {
                        val res = repository.fetchAndStoreScheduleFor3Days(screen, target, today)
                        scheduleMap = res.getOrDefault(emptyMap())
                    } else {
                        val map = mutableMapOf<String, List<GroupedLessonItem>>()
                        for (i in 0..2) {
                            val d = today.plusDays(i.toLong()).format(DateTimeFormatter.ISO_DATE)
                            val cached = repository.getGroupedLessons(screen, target, d)
                            if (cached != null) {
                                map[d] = cached
                            }
                        }
                        if (map.isEmpty()) {
                            val res = repository.fetchAndStoreScheduleFor3Days(screen, target, today)
                            scheduleMap = res.getOrDefault(emptyMap())
                        } else {
                            scheduleMap = map
                        }
                    }
                } else {
                    val isNext = selectedPeriodMode == 2
                    val res = repository.fetchWeekSchedule(screen, target, isNext)
                    scheduleMap = res.getOrDefault(emptyMap())
                }

                // Schedule pre-lesson alarms for today if enabled
                val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                val todayRaw = scheduleMap[todayStr] ?: emptyList()
                val todayFiltered = repository.filterLessonsBySubgroup(todayRaw, selectedSubgroup)
                if (todayFiltered.isNotEmpty() && !isTeacher) {
                    LessonAlarmScheduler.scheduleAlertsForToday(context, todayFiltered, repository)
                }

                statusMessage = "Обновлено из базы SQLite"
                isStatusError = false
            } catch (e: Exception) {
                statusMessage = "Ошибка: ${e.localizedMessage}"
                isStatusError = true
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(isTeacher, targetQuery, selectedPeriodMode) {
        if (!isTeacher) {
            lastStudentGroup = targetQuery
        } else {
            lastTeacherName = targetQuery
        }
        refreshFavorites()
        loadScheduleFromLocalOrApi(forceFetch = false)
    }

    // Dynamic autocomplete suggestions with debounce
    LaunchedEffect(isTeacher, targetQuery) {
        val q = targetQuery.trim()
        if (q.length >= 2) {
            delay(120) // debounce keystrokes
            try {
                searchSuggestions = if (isTeacher) {
                    TimeSyncBotApiClient.searchTeachers(q).take(6)
                } else {
                    TimeSyncBotApiClient.searchGroups(q).take(6)
                }
            } catch (e: Exception) {
                searchSuggestions = emptyList()
            }
        } else {
            searchSuggestions = emptyList()
        }
    }

    val todayDateStr = remember { LocalDate.now().format(DateTimeFormatter.ISO_DATE) }
    val rawTodayLessons = scheduleMap[todayDateStr] ?: emptyList()
    val todayFilteredLessons = remember(rawTodayLessons, selectedSubgroup) {
        repository.filterLessonsBySubgroup(rawTodayLessons, selectedSubgroup)
    }
    val currentLessonStatus = remember(todayFilteredLessons) {
        calculateCurrentLessonStatus(todayFilteredLessons)
    }

    PullToRefreshBox(
        isRefreshing = isLoading,
        onRefresh = {
            loadScheduleFromLocalOrApi(forceFetch = true)
            scope.launch {
                TimeSyncCompanionWidget.syncWidgetData(context, targetQuery.trim(), isTeacher)
                WorkManagerScheduler.scheduleDailySync(context)
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
        // Top App Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp).padding(end = 6.dp)
            )
            Text(
                text = "TimeSync Companion",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            // Force Refresh Button
            IconButton(
                onClick = {
                    loadScheduleFromLocalOrApi(forceFetch = true)
                    scope.launch {
                        TimeSyncCompanionWidget.syncWidgetData(context, targetQuery.trim(), isTeacher)
                        WorkManagerScheduler.scheduleDailySync(context)
                    }
                }
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = "Обновить расписание")
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Student vs Teacher Mode Selection (Material Chips with Icons)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = !isTeacher,
                onClick = {
                    if (isTeacher) {
                        lastTeacherName = targetQuery
                        onIsTeacherChange(false)
                        onTargetQueryChange(lastStudentGroup)
                    }
                },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text("Студент") }
            )

            FilterChip(
                selected = isTeacher,
                onClick = {
                    if (!isTeacher) {
                        lastStudentGroup = targetQuery
                        onIsTeacherChange(true)
                        onTargetQueryChange(lastTeacherName)
                    }
                },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text("Преподаватель") }
            )

            Spacer(modifier = Modifier.weight(1f))

            // Bookmark / Favorite Star button
            IconButton(
                onClick = {
                    val screen = if (isTeacher) "TEACHER" else "STUDENT"
                    val isFav = repository.toggleFavorite(screen, targetQuery.trim())
                    isFavoriteTarget = isFav
                    refreshFavorites()
                }
            ) {
                Icon(
                    imageVector = if (isFavoriteTarget) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "В избранное",
                    tint = if (isFavoriteTarget) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Favorites Bar (Horizontal chip list for quick switching)
        if (favorites.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(favorites) { fav ->
                    val isCurrent = fav.name.equals(targetQuery.trim(), ignoreCase = true)
                    FilterChip(
                        selected = isCurrent,
                        onClick = {
                            val newTeacherMode = (fav.type == "TEACHER")
                            onIsTeacherChange(newTeacherMode)
                            onTargetQueryChange(fav.name)
                            if (newTeacherMode) lastTeacherName = fav.name else lastStudentGroup = fav.name
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (fav.type == "TEACHER") Icons.Default.Person else Icons.Default.School,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(fav.name) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Target Input & Autocomplete Suggestions
        OutlinedTextField(
            value = targetQuery,
            onValueChange = {
                onTargetQueryChange(it)
                if (isTeacher) lastTeacherName = it else lastStudentGroup = it
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isTeacher) Icons.Default.Person else Icons.Default.School,
                    contentDescription = null
                )
            },
            label = { Text(if (isTeacher) "ФИО преподавателя" else "Название группы") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        // Autocomplete suggestions (подсказки) with case-insensitive matching
        if (searchSuggestions.isNotEmpty() && (searchSuggestions.size > 1 || !searchSuggestions.first().equals(targetQuery.trim(), ignoreCase = true))) {
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                searchSuggestions.forEach { suggestion ->
                    val isExact = suggestion.equals(targetQuery.trim(), ignoreCase = true)
                    FilterChip(
                        selected = isExact,
                        onClick = {
                            onTargetQueryChange(suggestion)
                            if (isTeacher) lastTeacherName = suggestion else lastStudentGroup = suggestion
                            searchSuggestions = emptyList()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isTeacher) Icons.Default.Person else Icons.Default.School,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Period Mode Switcher [ 3 Дня | Неделя | След. неделя ] with Material Icons
        TabRow(selectedTabIndex = selectedPeriodMode) {
            Tab(
                selected = selectedPeriodMode == 0,
                onClick = {
                    selectedPeriodMode = 0
                    repository.setDefaultPeriodMode(0)
                },
                icon = { Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(18.dp)) },
                text = { Text("3 дня") }
            )
            Tab(
                selected = selectedPeriodMode == 1,
                onClick = {
                    selectedPeriodMode = 1
                    repository.setDefaultPeriodMode(1)
                },
                icon = { Icon(Icons.Default.CalendarViewWeek, contentDescription = null, modifier = Modifier.size(18.dp)) },
                text = { Text("Неделя") }
            )
            Tab(
                selected = selectedPeriodMode == 2,
                onClick = {
                    selectedPeriodMode = 2
                    repository.setDefaultPeriodMode(2)
                },
                icon = { Icon(Icons.Default.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                text = { Text("След. неделя") }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Subgroup Selector [ Все | 1 подгр. | 2 подгр. ]
        if (!isTeacher) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Group,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(text = "Подгруппа:", style = MaterialTheme.typography.labelMedium)
                listOf(0 to "Все", 1 to "1 подгр.", 2 to "2 подгр.").forEach { (idx, label) ->
                    FilterChip(
                        selected = selectedSubgroup == idx,
                        onClick = {
                            selectedSubgroup = idx
                            repository.setActiveSubgroup(idx)
                            scope.launch {
                                TimeSyncCompanionWidget.syncWidgetData(context, targetQuery.trim(), isTeacher)
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Schedule Content Area
        if (selectedPeriodMode == 0) {
            // 3-Day View with Day Selector Pills
            val daysLabels = listOf("Сегодня", "Завтра", "Послезавтра")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                daysLabels.forEachIndexed { idx, label ->
                    val isSel = (selectedDayOffset == idx)
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedDayOffset = idx },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (selectedDayOffset == 0 && todayFilteredLessons.isNotEmpty()) {
                HeroStatusCard(status = currentLessonStatus)
                Spacer(modifier = Modifier.height(8.dp))
            }

            val targetDate = LocalDate.now().plusDays(selectedDayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
            val rawLessons = scheduleMap[targetDate] ?: emptyList()
            val lessons = repository.applyScheduleFilters(rawLessons, if (isTeacher) "TEACHER" else "STUDENT")

            CalendarDayEventsSection(
                repository = repository,
                dateStr = targetDate
            )
            Spacer(modifier = Modifier.height(8.dp))

            DayScheduleList(
                dateStr = targetDate,
                lessons = lessons,
                expandedLessonSet = expandedLessonSet,
                activeLessonId = if (targetDate == todayDateStr && currentLessonStatus.isOngoing) currentLessonStatus.activeLesson?.id else null,
                minutesLeft = currentLessonStatus.minutesLeft,
                trackedSubjects = trackedSubjectsState,
                onToggleTracked = { subject -> toggleTrackedSubject(subject) },
                onToggleExpand = { id ->
                    expandedLessonSet = if (expandedLessonSet.contains(id)) expandedLessonSet - id else expandedLessonSet + id
                }
            )
        } else {
            // Week / Next Week View
            val sortedDates = scheduleMap.keys.sorted()
            if (sortedDates.isEmpty() && !isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.EventBusy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Расписание на неделю отсутствует", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(sortedDates) { dateStr ->
                        val isDayExpanded = expandedDaySet.contains(dateStr)
                        val rawLessons = scheduleMap[dateStr] ?: emptyList()
                        val lessons = repository.applyScheduleFilters(rawLessons, if (isTeacher) "TEACHER" else "STUDENT")

                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                expandedDaySet = if (isDayExpanded) expandedDaySet - dateStr else expandedDaySet + dateStr
                            }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = formatRussianDayHeader(dateStr),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (lessons.isEmpty()) "Занятий нет" else "${lessons.size} пар(ы)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isDayExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = null
                                    )
                                }

                                AnimatedVisibility(visible = isDayExpanded) {
                                    Column(modifier = Modifier.padding(top = 10.dp)) {
                                        if (lessons.isEmpty()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.EventBusy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "В этот день занятий не запланировано",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            lessons.forEach { item ->
                                                LessonItemRowView(
                                                    item = item,
                                                    isExpanded = expandedLessonSet.contains(item.id),
                                                    isOngoing = (dateStr == todayDateStr && item.id == currentLessonStatus.activeLesson?.id),
                                                    minutesLeft = currentLessonStatus.minutesLeft,
                                                    trackedSubjects = trackedSubjectsState,
                                                    onToggleTracked = if (!isTeacher) { subject -> toggleTrackedSubject(subject) } else null,
                                                    onToggleExpand = { id ->
                                                        expandedLessonSet = if (expandedLessonSet.contains(id)) expandedLessonSet - id else expandedLessonSet + id
                                                    }
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
fun DayScheduleList(
    dateStr: String,
    lessons: List<GroupedLessonItem>,
    expandedLessonSet: Set<String>,
    activeLessonId: String? = null,
    minutesLeft: Long = 0,
    trackedSubjects: Set<String>? = null,
    onToggleTracked: ((String) -> Unit)? = null,
    onToggleExpand: (String) -> Unit
) {
    if (lessons.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.EventBusy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Занятий нет", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Свободный день ($dateStr)", style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(lessons) { item ->
                LessonItemRowView(
                    item = item,
                    isExpanded = expandedLessonSet.contains(item.id),
                    isOngoing = (item.id == activeLessonId),
                    minutesLeft = minutesLeft,
                    trackedSubjects = trackedSubjects,
                    onToggleTracked = onToggleTracked,
                    onToggleExpand = onToggleExpand
                )
            }
        }
    }
}

@Composable
fun LessonItemRowView(
    item: GroupedLessonItem,
    isExpanded: Boolean,
    isOngoing: Boolean = false,
    minutesLeft: Long = 0,
    trackedSubjects: Set<String>? = null,
    onToggleTracked: ((String) -> Unit)? = null,
    onToggleExpand: (String) -> Unit
) {
    val isMultiEntry = item.count > 1 || item.details.size > 1
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isMultiEntry) Modifier.clickable { onToggleExpand(item.id) }
                else Modifier
            ),
        shape = RoundedCornerShape(12.dp),
        colors = if (isOngoing) {
            CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            )
        } else {
            CardDefaults.outlinedCardColors()
        },
        border = if (isOngoing) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            CardDefaults.outlinedCardBorder()
        }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (isOngoing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp).padding(end = 4.dp)
                    )
                    Text(
                        text = "Идёт сейчас • осталось $minutesLeft мин",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Pair badge
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.padding(end = 10.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${item.pairNumber ?: 1} пара",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = item.time,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                // Title & meta info
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.subject,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val meta = listOfNotNull(item.classType, item.location?.let { "ауд. $it" }, item.secondaryInfo).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Drop-down toggle if multi-entry
                if (isMultiEntry) {
                    IconButton(onClick = { onToggleExpand(item.id) }) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Свернуть" else "Развернуть"
                        )
                    }
                }
            }

            if (isMultiEntry && isExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.details.forEach { detail ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                val trackTitle = detail.subject ?: detail.subgroup ?: detail.teacher ?: "Занятие"
                                val detailTracked = detail.subject != null &&
                                    (trackedSubjects?.any { it.equals(detail.subject!!.trim(), ignoreCase = true) } ?: false)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.AltRoute,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp).padding(end = 4.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = trackTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    // Track / untrack this specific direction (student screen only)
                                    if (onToggleTracked != null && detail.subject != null) {
                                        IconButton(
                                            onClick = { onToggleTracked(detail.subject) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (detailTracked) Icons.Default.Star else Icons.Default.StarBorder,
                                                contentDescription = if (detailTracked) "Не отслеживать предмет" else "Отслеживать предмет",
                                                tint = if (detailTracked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                val detailMeta = listOfNotNull(
                                    detail.classType,
                                    detail.subgroup?.takeIf { detail.subject != null },
                                    detail.teacher?.let { "Преп. $it" },
                                    detail.location?.let { "Ауд. $it" }
                                ).joinToString(" • ")
                                if (detailMeta.isNotBlank()) {
                                    Text(
                                        text = detailMeta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun calculateSmartCurrentPair(): Int {
    val now = LocalTime.now()
    return when {
        now.isBefore(LocalTime.of(10, 0)) -> 1
        now.isBefore(LocalTime.of(11, 40)) -> 2
        now.isBefore(LocalTime.of(13, 45)) -> 3
        now.isBefore(LocalTime.of(15, 40)) -> 4
        now.isBefore(LocalTime.of(17, 20)) -> 5
        now.isBefore(LocalTime.of(18, 55)) -> 6
        now.isBefore(LocalTime.of(20, 30)) -> 7
        else -> 1
    }
}

/**
 * Screen 2: Classroom Occupancy / Free Classrooms
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OccupancyScreen() {
    val scope = rememberCoroutineScope()
    var buildings by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedBuilding by remember { mutableStateOf("1") }
    var selectedPair by remember { mutableIntStateOf(calculateSmartCurrentPair()) }
    var selectedDayOffset by remember { mutableIntStateOf(0) } // 0 = Сегодня, 1 = Завтра
    var isLoading by remember { mutableStateOf(false) }
    var freeRoomsResponse by remember { mutableStateOf<FreeRoomsResponse?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadFreeRooms() {
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                val targetDate = LocalDate.now().plusDays(selectedDayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
                freeRoomsResponse = TimeSyncBotApiClient.getFreeRooms(
                    building = selectedBuilding,
                    pair = selectedPair,
                    date = targetDate
                )
            } catch (e: Exception) {
                errorMessage = e.localizedMessage
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            buildings = TimeSyncBotApiClient.getBuildings()
        } catch (e: Exception) {
            buildings = listOf("1", "2", "3", "4", "8", "14", "15", "16")
        }
        loadFreeRooms()
    }

    LaunchedEffect(selectedBuilding, selectedPair, selectedDayOffset) {
        loadFreeRooms()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.MeetingRoom,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp).padding(end = 6.dp)
            )
            Text(
                text = "Свободные аудитории",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "Поиск свободных аудиторий в корпусах ВятГУ для подготовки и отдыха",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Date selector [ Сегодня | Завтра ]
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedDayOffset == 0,
                onClick = {
                    selectedDayOffset = 0
                    selectedPair = calculateSmartCurrentPair()
                },
                label = { Text("Сегодня") }
            )
            FilterChip(
                selected = selectedDayOffset == 1,
                onClick = {
                    selectedDayOffset = 1
                    selectedPair = 1
                },
                label = { Text("Завтра") }
            )
            if (selectedDayOffset == 0) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Текущая пара: ${calculateSmartCurrentPair()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Building Chips
        Text(text = "Корпус университета:", style = MaterialTheme.typography.labelMedium)
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(buildings) { bld ->
                FilterChip(
                    selected = selectedBuilding == bld,
                    onClick = { selectedBuilding = bld },
                    label = { Text("Корпус $bld") }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Pair Selector (1 to 7)
        Text(text = "Номер пары:", style = MaterialTheme.typography.labelMedium)
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items((1..7).toList()) { pairNum ->
                FilterChip(
                    selected = selectedPair == pairNum,
                    onClick = { selectedPair = pairNum },
                    label = { Text("$pairNum пара") }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Free rooms content
        if (isLoading) {
            Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = "Ошибка загрузки: $errorMessage",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        } else {
            val rooms = freeRoomsResponse?.freeRooms ?: emptyList()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Корпус $selectedBuilding • $selectedPair пара (${freeRoomsResponse?.time ?: ""})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Свободных аудиторий: ${rooms.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (rooms.isEmpty()) {
                        Text("Нет свободных аудиторий в указанное время")
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rooms.forEach { room ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Text(
                                        text = room,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 3: Meetings & Common Free Windows Finder
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MeetingsScreen(repository: ScheduleRepository? = null) {
    val scope = rememberCoroutineScope()
    val initialGroup1 = repository?.getDefaultGroup() ?: "ИВТб-3301-05-00"
    var group1 by remember { mutableStateOf(initialGroup1) }
    var group2 by remember { mutableStateOf("ИВТб-3302-05-00") }
    var group1Suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var group2Suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var isSearching1 by remember { mutableStateOf(false) }
    var isSearching2 by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var freeSlots by remember { mutableStateOf<List<com.smileyfaceskobochka.timesynccompanion.data.FreeSlotDTO>>(emptyList()) }
    var statusText by remember { mutableStateOf("Выберите группы и дату для поиска общих свободных окон") }

    if (showDatePickerDialog) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePickerDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDatePickerDialog = false
                    }
                ) {
                    Text("Выбрать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePickerDialog = false }) {
                    Text("Отмена")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    LaunchedEffect(group1) {
        val q = group1.trim()
        if (q.length >= 2) {
            delay(120)
            isSearching1 = true
            try {
                group1Suggestions = TimeSyncBotApiClient.searchGroups(q).take(5)
            } catch (e: Exception) {
                group1Suggestions = emptyList()
            } finally {
                isSearching1 = false
            }
        } else {
            group1Suggestions = emptyList()
            isSearching1 = false
        }
    }

    LaunchedEffect(group2) {
        val q = group2.trim()
        if (q.length >= 2) {
            delay(120)
            isSearching2 = true
            try {
                group2Suggestions = TimeSyncBotApiClient.searchGroups(q).take(5)
            } catch (e: Exception) {
                group2Suggestions = emptyList()
            } finally {
                isSearching2 = false
            }
        } else {
            group2Suggestions = emptyList()
            isSearching2 = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp).padding(end = 6.dp)
            )
            Text(
                text = "Поиск общих окон",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "Находит общие свободные пары, когда ни у одной из групп нет занятий",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = group1,
            onValueChange = { group1 = it },
            leadingIcon = { Icon(Icons.Default.School, contentDescription = null) },
            trailingIcon = {
                if (isSearching1) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            },
            label = { Text("Первая группа") },
            placeholder = { Text("например: ИВТб-3301-05-00") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (group1Suggestions.isNotEmpty() && (group1Suggestions.size > 1 || !group1Suggestions.first().equals(group1.trim(), ignoreCase = true))) {
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                group1Suggestions.forEach { suggestion ->
                    val isExact = suggestion.equals(group1.trim(), ignoreCase = true)
                    FilterChip(
                        selected = isExact,
                        onClick = {
                            group1 = suggestion
                            group1Suggestions = emptyList()
                        },
                        leadingIcon = {
                            Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = group2,
            onValueChange = { group2 = it },
            leadingIcon = { Icon(Icons.Default.School, contentDescription = null) },
            trailingIcon = {
                if (isSearching2) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            },
            label = { Text("Вторая группа") },
            placeholder = { Text("например: ИВТб-3302-05-00") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (group2Suggestions.isNotEmpty() && (group2Suggestions.size > 1 || !group2Suggestions.first().equals(group2.trim(), ignoreCase = true))) {
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                group2Suggestions.forEach { suggestion ->
                    val isExact = suggestion.equals(group2.trim(), ignoreCase = true)
                    FilterChip(
                        selected = isExact,
                        onClick = {
                            group2 = suggestion
                            group2Suggestions = emptyList()
                        },
                        leadingIcon = {
                            Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Date selection
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val dayAfterTomorrow = today.plusDays(2)

        Text(
            text = "Дата для поиска:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = selectedDate == today,
                onClick = { selectedDate = today },
                leadingIcon = {
                    if (selectedDate == today) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    } else {
                        Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                },
                label = { Text("Сегодня") }
            )

            FilterChip(
                selected = selectedDate == tomorrow,
                onClick = { selectedDate = tomorrow },
                leadingIcon = {
                    if (selectedDate == tomorrow) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                },
                label = { Text("Завтра") }
            )

            FilterChip(
                selected = selectedDate == dayAfterTomorrow,
                onClick = { selectedDate = dayAfterTomorrow },
                leadingIcon = {
                    if (selectedDate == dayAfterTomorrow) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                },
                label = { Text("Послезавтра") }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        OutlinedCard(
            onClick = { showDatePickerDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp).padding(end = 8.dp)
                )
                val formattedSelected = formatRussianDayHeader(selectedDate.format(DateTimeFormatter.ISO_DATE))
                Text(
                    text = "Выбранная дата: $formattedSelected",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Календарь",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = {
                scope.launch {
                    isLoading = true
                    statusText = "Поиск взаимных свободных окон..."
                    try {
                        val canonical1 = repository?.resolveCanonicalTarget("STUDENT", group1.trim()) ?: group1.trim()
                        val canonical2 = repository?.resolveCanonicalTarget("STUDENT", group2.trim()) ?: group2.trim()
                        group1 = canonical1
                        group2 = canonical2
                        val targetDateStr = selectedDate.format(DateTimeFormatter.ISO_DATE)
                        val resp = TimeSyncBotApiClient.getCommonFreeSlots(
                            groups = listOf(canonical1, canonical2),
                            date = targetDateStr
                        )
                        freeSlots = resp.freePairs
                        val dayHeader = formatRussianDayHeader(targetDateStr)
                        statusText = if (resp.hasCommonSlots) {
                            "Найдено ${resp.freePairs.size} общих свободных пар на $dayHeader"
                        } else {
                            "Общих свободных окон на $dayHeader не найдено."
                        }
                    } catch (e: Exception) {
                        statusText = "Ошибка: ${e.localizedMessage}"
                    } finally {
                        isLoading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && group1.isNotBlank() && group2.isNotBlank()
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text("Найти общие окна")
        }

        Spacer(modifier = Modifier.height(14.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = statusText, modifier = Modifier.padding(14.dp))
        }

        if (freeSlots.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            val resultDayHeader = formatRussianDayHeader(selectedDate.format(DateTimeFormatter.ISO_DATE))
            Text(text = "Общие свободные пары на $resultDayHeader:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(freeSlots) { slot ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 10.dp)
                            )
                            Text(
                                text = "${slot.pairNumber} пара",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(80.dp)
                            )
                            Text(text = slot.time, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Read-only system calendar events for one day.
 * Hidden entirely when READ_CALENDAR permission is not granted (graceful degradation);
 * the permission is requested once per app session, and a restore card lets the
 * user grant it later from this screen.
 */
@Composable
fun CalendarDayEventsSection(
    repository: ScheduleRepository,
    dateStr: String
) {
    val context = LocalContext.current
    var permissionDeniedExplicitly by rememberSaveable { mutableStateOf(false) }
    var permissionRequestAttempted by rememberSaveable { mutableStateOf(false) }

    val date = try {
        LocalDate.parse(dateStr)
    } catch (e: Exception) {
        return
    }

    val hasPermission = CalendarEventReader.hasReadPermission(context)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestAttempted = true
        if (!granted) permissionDeniedExplicitly = true
    }

    if (!hasPermission) {
        // Ask once per session when the section is first shown
        if (!permissionRequestAttempted) {
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    permissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                }
            }
        }
        if (!permissionDeniedExplicitly && !permissionRequestAttempted) return
        // Permission requested but denied — offer a one-row re-request card
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp).padding(end = 6.dp)
                )
                Text(
                    text = "События календаря скрыты — разрешение не выдано",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { permissionLauncher.launch(Manifest.permission.READ_CALENDAR) }) {
                    Text("Разрешить")
                }
            }
        }
        return
    }

    val events = remember(dateStr) { CalendarEventReader.getEventsForDay(context, date) }
    if (events.isEmpty()) return

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp).padding(end = 6.dp)
                )
                Text(
                    text = "События календаря (${events.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            events.take(6).forEach { event ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        text = event.timeRangeText(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        event.calendarName?.let { cal ->
                            Text(
                                text = cal,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            if (events.size > 6) {
                Text(
                    text = "…и ещё ${events.size - 6}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun NotesScreen(repository: ScheduleRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var notes by remember { mutableStateOf(repository.getNotes()) }
    var showEditor by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }

    fun refresh() {
        notes = repository.getNotes()
        NoteAlarmScheduler.scheduleAll(context, repository)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.EditNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp).padding(end = 6.dp)
            )
            Text(
                text = "Заметки",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.weight(1f))
            Button(onClick = {
                editingNote = null
                showEditor = true
            }) {
                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Новая")
            }
        }
        Text(
            text = "Напоминания хранятся только на устройстве и сработают даже если приложение закрыто.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (notes.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.EditNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Заметок пока нет", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Нажмите «Новая», чтобы создать напоминание", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(notes) { note ->
                    NoteItemRow(
                        note = note,
                        onToggleDone = {
                            repository.setNoteDone(note.id, !note.isDone)
                            refresh()
                        },
                        onDelete = {
                            repository.deleteNote(note.id)
                            refresh()
                        },
                        onEdit = {
                            editingNote = note
                            showEditor = true
                        }
                    )
                }
            }
        }
    }

    if (showEditor) {
        NoteEditorDialog(
            initial = editingNote,
            onDismiss = { showEditor = false },
            onSave = { title, text, noteTime ->
                scope.launch(Dispatchers.IO) {
                    val existing = editingNote
                    if (existing != null) {
                        repository.updateNote(existing.id, title, text, noteTime)
                    } else {
                        repository.addNote(title, text, noteTime)
                    }
                    refresh()
                }
                showEditor = false
            }
        )
    }
}

@Composable
fun NoteItemRow(
    note: NoteItem,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    val isPast = try {
        java.time.LocalDateTime.parse(note.noteTime)
            .atZone(java.time.ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli() <= System.currentTimeMillis()
    } catch (e: Exception) { false }

    val displayTime = try {
        val dt = java.time.LocalDateTime.parse(note.noteTime)
        dt.format(DateTimeFormatter.ofPattern("d MMM • HH:mm"))
    } catch (e: Exception) { note.noteTime }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = if (note.isDone || isPast) {
            CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            )
        } else {
            CardDefaults.outlinedCardColors()
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onEdit() }
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Checkbox(checked = note.isDone, onCheckedChange = { onToggleDone() })
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (note.isDone) TextDecoration.LineThrough else null,
                    maxLines = 2
                )
                if (note.text.isNotBlank()) {
                    Text(
                        text = note.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = if (note.isDone) TextDecoration.LineThrough else null,
                        maxLines = 3
                    )
                }
                Text(
                    text = displayTime + if (isPast && !note.isDone) " (уже прошло)" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Удалить заметку",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorDialog(
    initial: NoteItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, text: String, noteTime: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var text by remember { mutableStateOf(initial?.text ?: "") }
    var selectedDate by remember {
        mutableStateOf(
            initial?.let { n ->
                try { java.time.LocalDateTime.parse(n.noteTime).toLocalDate() } catch (e: Exception) { null }
            } ?: LocalDate.now()
        )
    }
    var selectedTime by remember {
        mutableStateOf(
            initial?.let { n ->
                try { java.time.LocalDateTime.parse(n.noteTime).toLocalTime() } catch (e: Exception) { null }
            } ?: LocalTime.of(12, 0)
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новая заметка" else "Редактировать заметку") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название") },
                    placeholder = { Text("например: Курсач") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Текст заметки") },
                    placeholder = { Text("например: Отдать курсач") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(selectedDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(selectedTime.format(DateTimeFormatter.ofPattern("HH:mm")))
                    }
                }

                if (title.isNotBlank()) {
                    Text(
                        text = "Напоминание придёт ${selectedDate.format(DateTimeFormatter.ofPattern("dd.MM"))} в ${selectedTime.format(DateTimeFormatter.ofPattern("HH:mm"))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && text.isNotBlank(),
                onClick = { onSave(title.trim(), text.trim(), java.time.LocalDateTime.of(selectedDate, selectedTime).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)) }
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("Выбрать") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedTime.hour,
            initialMinute = selectedTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Время напоминания") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState, layoutType = TimePickerLayoutType.Vertical)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                    showTimePicker = false
                }) { Text("Выбрать") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Отмена") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    repository: ScheduleRepository,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    onDefaultGroupChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var notifyDaily by remember { mutableStateOf(repository.getNotifyDaily()) }
    var notifyDailyTime by remember { mutableStateOf(repository.getNotifyDailyTime()) }
    var notifyBeforeLesson by remember { mutableStateOf(repository.getNotifyBeforeLesson()) }
    var notifyBeforeMinutes by remember { mutableIntStateOf(repository.getNotifyBeforeMinutes()) }

    var defaultPeriodMode by remember { mutableIntStateOf(repository.getDefaultPeriodMode()) }
    var showTeachers by remember { mutableStateOf(repository.getShowTeachers()) }
    var showBuilding by remember { mutableStateOf(repository.getShowBuilding()) }
    var showWindows by remember { mutableStateOf(repository.getShowWindows()) }
    var activeSubgroup by remember { mutableIntStateOf(repository.getActiveSubgroup()) }

    var healthResponse by remember { mutableStateOf<HealthResponse?>(null) }
    var isCheckingHealth by remember { mutableStateOf(false) }
    var apiHostInput by remember { mutableStateOf(repository.getApiBaseUrl()) }
    var hostStatusMessage by remember { mutableStateOf<String?>(null) }
    var hostStatusIsError by remember { mutableStateOf(false) }
    var cacheInfo by remember { mutableStateOf(repository.getCacheStatusSummary(if (repository.getIsTeacherMode()) "TEACHER" else "STUDENT", repository.getSelectedQuery())) }
    var actionMessage by remember { mutableStateOf<String?>(null) }

    fun checkHealth(targetUrl: String = repository.getApiBaseUrl()) {
        scope.launch {
            isCheckingHealth = true
            hostStatusMessage = null
            try {
                var clean = targetUrl.trim().trimEnd('/')
                if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
                    clean = "https://$clean"
                }
                val resp = TimeSyncBotApiClient.getHealth(clean)
                healthResponse = resp
                hostStatusIsError = false
                hostStatusMessage = "Подключение успешно (HTTP 200, статус: ${resp.status})"
            } catch (e: Exception) {
                healthResponse = null
                hostStatusIsError = true
                hostStatusMessage = "Ошибка подключения: ${e.localizedMessage ?: "сервер недоступен"}"
            } finally {
                isCheckingHealth = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            actionMessage = "Разрешение на уведомления предоставлено"
        } else {
            actionMessage = "Уведомления отключены в настройках системы"
        }
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        checkHealth(repository.getApiBaseUrl())
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp).padding(end = 6.dp)
                )
                Text(
                    text = "Настройки",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Темы оформления, виджет, уведомления и параметры отображения",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Section 0: Primary Student Group & Profile
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Основная учебная группа",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Используется по умолчанию для расписания, виджета на рабочем столе и утренних уведомлений.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    var groupInput by remember { mutableStateOf(repository.getDefaultGroup()) }
                    var groupSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
                    var isSearching by remember { mutableStateOf(false) }
                    var isSavingGroup by remember { mutableStateOf(false) }

                    // Fast dynamic search from API like in main group search
                    LaunchedEffect(groupInput) {
                        val q = groupInput.trim()
                        if (q.length >= 2) {
                            delay(120) // debounce typing
                            isSearching = true
                            try {
                                groupSuggestions = TimeSyncBotApiClient.searchGroups(q).take(5)
                            } catch (e: Exception) {
                                groupSuggestions = emptyList()
                            } finally {
                                isSearching = false
                            }
                        } else {
                            groupSuggestions = emptyList()
                            isSearching = false
                        }
                    }

                    OutlinedTextField(
                        value = groupInput,
                        onValueChange = { groupInput = it },
                        label = { Text("Номер группы") },
                        placeholder = { Text("например: ИВТб-3301-05-00") },
                        leadingIcon = {
                            Icon(Icons.Default.School, contentDescription = null)
                        },
                        trailingIcon = {
                            if (isSearching || isSavingGroup) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else if (groupInput.isNotBlank()) {
                                IconButton(onClick = {
                                    val clean = groupInput.trim()
                                    if (clean.isNotBlank()) {
                                        scope.launch {
                                            isSavingGroup = true
                                            val canonical = groupSuggestions.firstOrNull { it.equals(clean, ignoreCase = true) }
                                                ?: repository.resolveCanonicalTarget("STUDENT", clean)
                                            groupInput = canonical
                                            repository.setDefaultGroup(canonical)
                                            onDefaultGroupChange(canonical)
                                            repository.fetchAndStoreScheduleFor3Days("STUDENT", canonical)
                                            TimeSyncCompanionWidget.syncWidgetData(context, canonical, false)
                                            cacheInfo = repository.getCacheStatusSummary("STUDENT", canonical)
                                            actionMessage = "Основная группа сохранена: $canonical"
                                            groupSuggestions = emptyList()
                                            isSavingGroup = false
                                        }
                                    }
                                }) {
                                    Icon(Icons.Default.Check, contentDescription = "Сохранить")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    // Fast search results matching the query
                    if (groupSuggestions.isNotEmpty() && (groupSuggestions.size > 1 || !groupSuggestions.first().equals(groupInput.trim(), ignoreCase = true))) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = "Найдено в базе ВятГУ:", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            groupSuggestions.forEach { suggestion ->
                                FilterChip(
                                    selected = groupInput.trim().equals(suggestion, ignoreCase = true),
                                    onClick = {
                                        groupInput = suggestion
                                        groupSuggestions = emptyList()
                                        scope.launch {
                                            isSavingGroup = true
                                            repository.setDefaultGroup(suggestion)
                                            onDefaultGroupChange(suggestion)
                                            repository.fetchAndStoreScheduleFor3Days("STUDENT", suggestion)
                                            TimeSyncCompanionWidget.syncWidgetData(context, suggestion, false)
                                            cacheInfo = repository.getCacheStatusSummary("STUDENT", suggestion)
                                            actionMessage = "Основная группа установлена: $suggestion"
                                            isSavingGroup = false
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(14.dp))
                                    },
                                    label = { Text(suggestion) }
                                )
                            }
                        }
                    } else {
                        // If no active search, show favorite student groups if any
                        val favoriteGroups = remember { repository.getFavorites().filter { it.type == "STUDENT" } }
                        if (favoriteGroups.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "Избранные группы:", style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                favoriteGroups.forEach { fav ->
                                    FilterChip(
                                        selected = groupInput.trim().equals(fav.name, ignoreCase = true),
                                        onClick = {
                                            groupInput = fav.name
                                            groupSuggestions = emptyList()
                                            scope.launch {
                                                isSavingGroup = true
                                                repository.setDefaultGroup(fav.name)
                                                onDefaultGroupChange(fav.name)
                                                repository.fetchAndStoreScheduleFor3Days("STUDENT", fav.name)
                                                TimeSyncCompanionWidget.syncWidgetData(context, fav.name, false)
                                                cacheInfo = repository.getCacheStatusSummary("STUDENT", fav.name)
                                                actionMessage = "Основная группа сохранена: ${fav.name}"
                                                isSavingGroup = false
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                                        },
                                        label = { Text(fav.name) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(text = "Подгруппа:", style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(0 to "Вся группа", 1 to "1-я подгруппа", 2 to "2-я подгруппа").forEach { (sub, label) ->
                            FilterChip(
                                selected = activeSubgroup == sub,
                                onClick = {
                                    activeSubgroup = sub
                                    repository.setActiveSubgroup(sub)
                                    scope.launch {
                                        val curGroup = repository.getDefaultGroup()
                                        TimeSyncCompanionWidget.syncWidgetData(context, curGroup, false)
                                    }
                                },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (!groupInput.trim().equals(repository.getDefaultGroup(), ignoreCase = true)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val clean = groupInput.trim()
                                if (clean.isNotBlank()) {
                                    scope.launch {
                                        isSavingGroup = true
                                        val canonical = groupSuggestions.firstOrNull { it.equals(clean, ignoreCase = true) }
                                            ?: repository.resolveCanonicalTarget("STUDENT", clean)
                                        groupInput = canonical
                                        repository.setDefaultGroup(canonical)
                                        onDefaultGroupChange(canonical)
                                        repository.fetchAndStoreScheduleFor3Days("STUDENT", canonical)
                                        TimeSyncCompanionWidget.syncWidgetData(context, canonical, false)
                                        cacheInfo = repository.getCacheStatusSummary("STUDENT", canonical)
                                        actionMessage = "Основная группа сохранена: $canonical"
                                        isSavingGroup = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isSavingGroup) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Сохранить и применить к виджету")
                        }
                    }
                }
            }
        }

        // Section 0.5: Primary Teacher Profile
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Основной преподаватель",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Используется по умолчанию в режиме преподавателя для быстрого доступа к расписанию.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    var teacherInput by remember { mutableStateOf(repository.getDefaultTeacher()) }
                    var teacherSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
                    var isSearchingTeacher by remember { mutableStateOf(false) }
                    var isSavingTeacher by remember { mutableStateOf(false) }

                    LaunchedEffect(teacherInput) {
                        val q = teacherInput.trim()
                        if (q.length >= 2) {
                            delay(120) // debounce typing
                            isSearchingTeacher = true
                            try {
                                teacherSuggestions = TimeSyncBotApiClient.searchTeachers(q).take(5)
                            } catch (e: Exception) {
                                teacherSuggestions = emptyList()
                            } finally {
                                isSearchingTeacher = false
                            }
                        } else {
                            teacherSuggestions = emptyList()
                            isSearchingTeacher = false
                        }
                    }

                    OutlinedTextField(
                        value = teacherInput,
                        onValueChange = { teacherInput = it },
                        label = { Text("ФИО преподавателя") },
                        placeholder = { Text("например: Долженкова М.Л.") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null)
                        },
                        trailingIcon = {
                            if (isSearchingTeacher || isSavingTeacher) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else if (teacherInput.isNotBlank()) {
                                IconButton(onClick = {
                                    val clean = teacherInput.trim()
                                    if (clean.isNotBlank()) {
                                        scope.launch {
                                            isSavingTeacher = true
                                            val canonical = teacherSuggestions.firstOrNull { it.equals(clean, ignoreCase = true) }
                                                ?: repository.resolveCanonicalTarget("TEACHER", clean)
                                            teacherInput = canonical
                                            repository.setDefaultTeacher(canonical)
                                            repository.fetchAndStoreScheduleFor3Days("TEACHER", canonical)
                                            actionMessage = "Преподаватель сохранён: $canonical"
                                            teacherSuggestions = emptyList()
                                            isSavingTeacher = false
                                        }
                                    }
                                }) {
                                    Icon(Icons.Default.Check, contentDescription = "Сохранить")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (teacherSuggestions.isNotEmpty() && (teacherSuggestions.size > 1 || !teacherSuggestions.first().equals(teacherInput.trim(), ignoreCase = true))) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = "Найдено в базе ВятГУ:", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            teacherSuggestions.forEach { suggestion ->
                                FilterChip(
                                    selected = teacherInput.trim().equals(suggestion, ignoreCase = true),
                                    onClick = {
                                        teacherInput = suggestion
                                        teacherSuggestions = emptyList()
                                        scope.launch {
                                            isSavingTeacher = true
                                            repository.setDefaultTeacher(suggestion)
                                            repository.fetchAndStoreScheduleFor3Days("TEACHER", suggestion)
                                            actionMessage = "Преподаватель установлен: $suggestion"
                                            isSavingTeacher = false
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(14.dp))
                                    },
                                    label = { Text(suggestion) }
                                )
                            }
                        }
                    } else {
                        val favoriteTeachers = remember { repository.getFavorites().filter { it.type == "TEACHER" } }
                        if (favoriteTeachers.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "Избранные преподаватели:", style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                favoriteTeachers.forEach { fav ->
                                    FilterChip(
                                        selected = teacherInput.trim().equals(fav.name, ignoreCase = true),
                                        onClick = {
                                            teacherInput = fav.name
                                            teacherSuggestions = emptyList()
                                            scope.launch {
                                                isSavingTeacher = true
                                                repository.setDefaultTeacher(fav.name)
                                                repository.fetchAndStoreScheduleFor3Days("TEACHER", fav.name)
                                                actionMessage = "Преподаватель сохранён: ${fav.name}"
                                                isSavingTeacher = false
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                                        },
                                        label = { Text(fav.name) }
                                    )
                                }
                            }
                        }
                    }

                    if (!teacherInput.trim().equals(repository.getDefaultTeacher(), ignoreCase = true)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val clean = teacherInput.trim()
                                if (clean.isNotBlank()) {
                                    scope.launch {
                                        isSavingTeacher = true
                                        val canonical = teacherSuggestions.firstOrNull { it.equals(clean, ignoreCase = true) }
                                            ?: repository.resolveCanonicalTarget("TEACHER", clean)
                                        teacherInput = canonical
                                        repository.setDefaultTeacher(canonical)
                                        repository.fetchAndStoreScheduleFor3Days("TEACHER", canonical)
                                        actionMessage = "Преподаватель сохранён: $canonical"
                                        isSavingTeacher = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isSavingTeacher) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Сохранить преподавателя")
                        }
                    }
                }
            }
        }

        // Section 1: Themes & Wallpaper Colors
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Оформление и тема",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(text = "Режим темы:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            Triple("system", "Авто", Icons.Default.BrightnessAuto),
                            Triple("light", "Светлая", Icons.Default.LightMode),
                            Triple("dark", "Тёмная", Icons.Default.DarkMode)
                        ).forEach { (mode, label, icon) ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Цвета из обоев (Material You)", fontWeight = FontWeight.Medium)
                            Text(
                                "Адаптировать акцентные цвета приложения под системные обои Android 12+",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = dynamicColor,
                            onCheckedChange = { onDynamicColorChange(it) }
                        )
                    }
                }
            }
        }

        // Section 2: Schedule Display Preferences
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Отображение расписания",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(text = "Период по умолчанию:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            0 to ("3 дня" to Icons.Default.Today),
                            1 to ("Неделя" to Icons.Default.CalendarViewWeek),
                            2 to ("След. неделя" to Icons.Default.EventRepeat)
                        ).forEach { (idx, pair) ->
                            val (label, icon) = pair
                            FilterChip(
                                selected = defaultPeriodMode == idx,
                                onClick = {
                                    defaultPeriodMode = idx
                                    repository.setDefaultPeriodMode(idx)
                                },
                                leadingIcon = { Icon(icon, null, Modifier.size(16.dp)) },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Показывать преподавателей", fontWeight = FontWeight.Medium)
                            Text("Отображать ФИО преподавателя в строке занятия", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = showTeachers,
                            onCheckedChange = {
                                showTeachers = it
                                repository.setShowTeachers(it)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Показывать корпуса и аудитории", fontWeight = FontWeight.Medium)
                            Text("Отображать номер аудитории и корпус занятия", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = showBuilding,
                            onCheckedChange = {
                                showBuilding = it
                                repository.setShowBuilding(it)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Выделять свободные окна", fontWeight = FontWeight.Medium)
                            Text("Показывать промежутки между парами", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = showWindows,
                            onCheckedChange = {
                                showWindows = it
                                repository.setShowWindows(it)
                            }
                        )
                    }
                }
            }
        }

        // Section 2.5: Tracked (favourite) subjects — drive the schedule filter
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Отслеживаемые предметы",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Отмечайте предметы звёздочкой в расписании — в приложении и на виджете будут показываться только они. Если список пуст, показывается всё расписание.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val trackedNow = repository.getTrackedSubjects()
                    if (trackedNow.isEmpty()) {
                        Text(
                            text = "Источник фильтра пуст: показываются все предметы.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            trackedNow.forEach { subj ->
                                InputChip(
                                    selected = false,
                                    onClick = { },
                                    label = { Text(subj, maxLines = 1) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Убрать $subj",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable {
                                                    repository.removeTrackedSubject(subj)
                                                    scope.launch { TimeSyncCompanionWidget.syncWidgetData(context, repository.getSelectedQuery(), repository.getIsTeacherMode()) }
                                                }
                                        )
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = {
                            scope.launch {
                                repository.clearTrackedSubjects()
                                TimeSyncCompanionWidget.syncWidgetData(context, repository.getSelectedQuery(), repository.getIsTeacherMode())
                            }
                        }) {
                            Text("Очистить все")
                        }
                    }
                }
            }
        }

        // Section 3: Notifications
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Уведомления и оповещения",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Утренний дайджест пар", fontWeight = FontWeight.Medium)
                            Text("Ежедневный список занятий каждое утро", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = notifyDaily,
                            onCheckedChange = {
                                notifyDaily = it
                                repository.setNotifyDaily(it)
                                if (it) {
                                    requestNotificationPermission()
                                }
                                WorkManagerScheduler.scheduleDailySync(context)
                                // Exact daily alarm at notify_daily_time (fixes drifting digest)
                                DigestAlarmScheduler.schedule(context)
                            }
                        )
                    }

                    if (notifyDaily) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = "Время отправки:", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("06:30", "07:00", "07:30", "08:00").forEach { timeStr ->
                                FilterChip(
                                    selected = notifyDailyTime == timeStr,
                                    onClick = {
                                        notifyDailyTime = timeStr
                                        repository.setNotifyDailyTime(timeStr)
                                        DigestAlarmScheduler.schedule(context)
                                    },
                                    label = { Text(timeStr) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Оповещение перед парой", fontWeight = FontWeight.Medium)
                            Text("Напоминание с номером аудитории до начала", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = notifyBeforeLesson,
                            onCheckedChange = {
                                notifyBeforeLesson = it
                                repository.setNotifyBeforeLesson(it)
                                if (it) {
                                    requestNotificationPermission()
                                    scope.launch {
                                        val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                                        val curGroup = repository.getDefaultGroup()
                                        val todayLessons = repository.getGroupedLessons("STUDENT", curGroup, todayStr) ?: emptyList()
                                        val filtered = repository.filterLessonsBySubgroup(todayLessons, repository.getActiveSubgroup())
                                        if (filtered.isNotEmpty()) {
                                            LessonAlarmScheduler.scheduleAlertsForToday(context, filtered, repository)
                                        }
                                    }
                                } else {
                                    LessonAlarmScheduler.cancelAllAlerts(context)
                                }
                            }
                        )
                    }

                    if (notifyBeforeLesson) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = "За сколько минут предупреждать:", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(10, 15, 20, 30).forEach { mins ->
                                FilterChip(
                                    selected = notifyBeforeMinutes == mins,
                                    onClick = {
                                        notifyBeforeMinutes = mins
                                        repository.setNotifyBeforeMinutes(mins)
                                        if (notifyBeforeLesson) {
                                            scope.launch {
                                                val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                                                val curGroup = repository.getDefaultGroup()
                                                val todayLessons = repository.getGroupedLessons("STUDENT", curGroup, todayStr) ?: emptyList()
                                                val filtered = repository.filterLessonsBySubgroup(todayLessons, repository.getActiveSubgroup())
                                                if (filtered.isNotEmpty()) {
                                                    LessonAlarmScheduler.scheduleAlertsForToday(context, filtered, repository)
                                                }
                                            }
                                        }
                                    },
                                    label = { Text("$mins мин") }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = {
                            requestNotificationPermission()
                            ScheduleNotificationManager.showTestNotification(context)
                            actionMessage = "Тестовое уведомление отправлено"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Отправить тестовое уведомление")
                    }
                }
            }
        }

        // Section 4: Widget & Local Storage
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Виджет и кэш SQLite",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = cacheInfo, style = MaterialTheme.typography.bodySmall)

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val screen = if (repository.getIsTeacherMode()) "TEACHER" else "STUDENT"
                                    val target = repository.getSelectedQuery()
                                    repository.fetchAndStoreScheduleFor3Days(screen, target)
                                    TimeSyncCompanionWidget.syncWidgetData(context, target, repository.getIsTeacherMode())
                                    cacheInfo = repository.getCacheStatusSummary(screen, target)
                                    actionMessage = "Виджет и локальный кэш синхронизированы"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Обновить виджет")
                        }

                        OutlinedButton(
                            onClick = {
                                repository.clearScheduleCache()
                                val screen = if (repository.getIsTeacherMode()) "TEACHER" else "STUDENT"
                                cacheInfo = repository.getCacheStatusSummary(screen, repository.getSelectedQuery())
                                actionMessage = "Кэш SQLite очищен"
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Очистить кэш")
                        }
                    }

                    if (actionMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp).padding(end = 4.dp)
                            )
                            Text(
                                text = actionMessage ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Section 5: API Server Connection & Self-Hosting
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Сервер TimeSync API (Self-Hosting)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Prominent Warning Box
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp).padding(end = 8.dp)
                            )
                            Column {
                                Text(
                                    text = "Изменяйте этот параметр только если понимаете, что делаете!",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Неверный адрес или недоступный сервер приведёт к потере синхронизации расписания, сбоям виджета и уведомлений.\n(Change this only if you know what you're doing)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = apiHostInput,
                        onValueChange = {
                            apiHostInput = it
                            hostStatusMessage = null
                        },
                        label = { Text("URL-адрес API") },
                        placeholder = { Text(TimeSyncBotApiClient.DEFAULT_BASE_URL) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (healthResponse?.status == "ok") Icons.Default.CloudDone else Icons.Default.CloudQueue,
                                contentDescription = null,
                                tint = if (healthResponse?.status == "ok") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (isCheckingHealth) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Текущий адрес: ${repository.getApiBaseUrl()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { checkHealth(apiHostInput.trim()) },
                            enabled = !isCheckingHealth && apiHostInput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Проверить")
                        }

                        Button(
                            onClick = {
                                var clean = apiHostInput.trim().trimEnd('/')
                                if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
                                    clean = "https://$clean"
                                }
                                repository.setApiBaseUrl(clean)
                                apiHostInput = repository.getApiBaseUrl()
                                hostStatusIsError = false
                                hostStatusMessage = "Адрес API успешно сохранён: $clean"
                                checkHealth(clean)
                            },
                            enabled = !isCheckingHealth && apiHostInput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Сохранить")
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = {
                            repository.resetApiBaseUrl()
                            apiHostInput = repository.getApiBaseUrl()
                            hostStatusIsError = false
                            hostStatusMessage = "Сброшено на сервер по умолчанию"
                            checkHealth(apiHostInput)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Сбросить по умолчанию")
                    }

                    if (hostStatusMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (hostStatusIsError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (hostStatusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp).padding(end = 4.dp)
                            )
                            Text(
                                text = hostStatusMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hostStatusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    val health = healthResponse
                    if (health != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("• Статус сервера: ${health.status}", style = MaterialTheme.typography.bodySmall)
                                Text("• База данных: ${if (health.databaseConnected) "подключена" else "ошибка"}", style = MaterialTheme.typography.bodySmall)
                                Text("• Отслеживаемых групп: ${health.trackedGroupsCount}", style = MaterialTheme.typography.bodySmall)
                                Text("• Преподавателей: ${health.teachersCount}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // Section 6: About
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp).padding(end = 8.dp)
                    )
                    Column {
                        Text(
                            text = "О приложении",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "TimeSync Companion ${AppVersion.name} (сборка ${AppVersion.code})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Material 3 • Jetpack Glance • SQLite Offline Sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

fun formatRussianDayHeader(dateStr: String): String {
    return try {
        val date = LocalDate.parse(dateStr)
        val dayOfWeekRussian = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "Понедельник"
            DayOfWeek.TUESDAY -> "Вторник"
            DayOfWeek.WEDNESDAY -> "Среда"
            DayOfWeek.THURSDAY -> "Четверг"
            DayOfWeek.FRIDAY -> "Пятница"
            DayOfWeek.SATURDAY -> "Суббота"
            DayOfWeek.SUNDAY -> "Воскресенье"
            null -> ""
        }
        val formatted = date.format(DateTimeFormatter.ofPattern("dd.MM"))
        "$dayOfWeekRussian ($formatted)"
    } catch (e: Exception) {
        dateStr
    }
}
