package com.m3.widget.glance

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m3.widget.glance.data.CurriculumRecord
import com.m3.widget.glance.data.FavoriteItem
import com.m3.widget.glance.data.FreeRoomsResponse
import com.m3.widget.glance.data.GroupedLessonItem
import com.m3.widget.glance.data.HealthResponse
import com.m3.widget.glance.data.ScheduleRepository
import com.m3.widget.glance.data.TimeSyncBotApiClient
import com.m3.widget.glance.notification.ScheduleNotificationManager
import com.m3.widget.glance.widget.M3GlanceWidget
import com.m3.widget.glance.worker.WorkManagerScheduler
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ScheduleNotificationManager.initChannels(applicationContext)
        setContent {
            MaterialTheme {
                TimeSyncCompanionApp()
            }
        }
    }
}

enum class NavigationScreen(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    SCHEDULE("Расписание", Icons.Default.CalendarMonth),
    OCCUPANCY("Аудитории", Icons.Default.MeetingRoom),
    MEETINGS("Встречи", Icons.Default.Groups),
    SETTINGS("Настройки", Icons.Default.Settings)
}

@Composable
fun TimeSyncCompanionApp() {
    val context = LocalContext.current
    val repository = remember { ScheduleRepository(context) }
    var currentScreen by remember { mutableStateOf(NavigationScreen.SCHEDULE) }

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
                NavigationScreen.SCHEDULE -> ScheduleScreen(repository)
                NavigationScreen.OCCUPANCY -> OccupancyScreen()
                NavigationScreen.MEETINGS -> MeetingsScreen()
                NavigationScreen.SETTINGS -> SettingsScreen(repository)
            }
        }
    }
}

/**
 * Main Schedule Screen with 3-Day, Week, and Next-Week navigation, Favorites, Subgroups, and Expandable Cards.
 */
@Composable
fun ScheduleScreen(repository: ScheduleRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isTeacher by remember { mutableStateOf(false) }
    var targetQuery by remember { mutableStateOf("ИВТб-1301-06-00") }
    var selectedPeriodMode by remember { mutableIntStateOf(0) } // 0 = 3 Дня, 1 = Неделя, 2 = След. неделя
    var selectedDayOffset by remember { mutableIntStateOf(0) } // 0 = Сегодня, 1 = Завтра, 2 = Послезавтра
    var selectedSubgroup by remember { mutableIntStateOf(repository.getActiveSubgroup()) }

    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var favorites by remember { mutableStateOf<List<FavoriteItem>>(emptyList()) }
    var isFavoriteTarget by remember { mutableStateOf(false) }
    var searchSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    // Schedule Cache: Map<DateStr, List<GroupedLessonItem>>
    var scheduleMap by remember { mutableStateOf<Map<String, List<GroupedLessonItem>>>(emptyMap()) }
    var expandedDaySet by remember { mutableStateOf<Set<String>>(emptySet()) }
    var expandedLessonSet by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun refreshFavorites() {
        favorites = repository.getFavorites()
        val screen = if (isTeacher) "TEACHER" else "STUDENT"
        isFavoriteTarget = repository.isFavorite(screen, targetQuery.trim())
    }

    fun loadScheduleFromLocalOrApi(forceFetch: Boolean = false) {
        scope.launch {
            isLoading = true
            val screen = if (isTeacher) "TEACHER" else "STUDENT"
            val target = targetQuery.trim()

            try {
                if (selectedPeriodMode == 0) {
                    // 3-day window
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
                    // Week or Next Week
                    val isNext = selectedPeriodMode == 2
                    val res = repository.fetchWeekSchedule(screen, target, isNext)
                    scheduleMap = res.getOrDefault(emptyMap())
                }
                statusMessage = "✅ Обновлено из SQLite/API"
            } catch (e: Exception) {
                statusMessage = "❌ Ошибка: ${e.localizedMessage}"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(isTeacher, targetQuery, selectedPeriodMode) {
        refreshFavorites()
        loadScheduleFromLocalOrApi(forceFetch = false)

        if (targetQuery.trim().length >= 2) {
            try {
                searchSuggestions = if (isTeacher) {
                    TimeSyncBotApiClient.searchTeachers(targetQuery.trim()).take(4)
                } else {
                    TimeSyncBotApiClient.searchGroups(targetQuery.trim()).take(4)
                }
            } catch (e: Exception) {
                searchSuggestions = emptyList()
            }
        } else {
            searchSuggestions = emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Top App Bar / Title
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp).padding(end = 8.dp)
            )
            Text(
                text = "TimeSync Companion",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            // Refresh & Sync to Widget
            IconButton(
                onClick = {
                    loadScheduleFromLocalOrApi(forceFetch = true)
                    scope.launch {
                        M3GlanceWidget.syncWidgetData(context, targetQuery.trim(), isTeacher)
                        WorkManagerScheduler.scheduleDailySync(context)
                    }
                }
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = "Синхронизировать")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Student vs Teacher Mode Toggle & Favorite Star
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = !isTeacher,
                onClick = {
                    isTeacher = false
                    targetQuery = "ИВТб-1301-06-00"
                },
                label = { Text("🎓 Группа") }
            )
            FilterChip(
                selected = isTeacher,
                onClick = {
                    isTeacher = true
                    targetQuery = "Долженкова М.Л."
                },
                label = { Text("👨‍🏫 Преподаватель") }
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
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(favorites) { fav ->
                    val isCurrent = (fav.name == targetQuery.trim())
                    FilterChip(
                        selected = isCurrent,
                        onClick = {
                            isTeacher = (fav.type == "TEACHER")
                            targetQuery = fav.name
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (fav.type == "TEACHER") Icons.Default.Person else Icons.Default.Group,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(fav.name) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Target Input & Autocomplete Suggestions
        OutlinedTextField(
            value = targetQuery,
            onValueChange = { targetQuery = it },
            label = { Text(if (isTeacher) "ФИО преподавателя" else "Название группы") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (searchSuggestions.isNotEmpty() && searchSuggestions.firstOrNull() != targetQuery) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                searchSuggestions.forEach { suggestion ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.clickable {
                            targetQuery = suggestion
                            searchSuggestions = emptyList()
                        }
                    ) {
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Period Mode Switcher [ 📅 3 Дня | 🗓️ Неделя | ⏭️ След. неделя ]
        TabRow(selectedTabIndex = selectedPeriodMode) {
            Tab(
                selected = selectedPeriodMode == 0,
                onClick = { selectedPeriodMode = 0 },
                text = { Text("3 Дня") }
            )
            Tab(
                selected = selectedPeriodMode == 1,
                onClick = { selectedPeriodMode = 1 },
                text = { Text("Неделя") }
            )
            Tab(
                selected = selectedPeriodMode == 2,
                onClick = { selectedPeriodMode = 2 },
                text = { Text("След. неделя") }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Subgroup Selector [ Все | 1 подгр. | 2 подгр. ]
        if (!isTeacher) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Подгруппа:", style = MaterialTheme.typography.labelMedium)
                listOf(0 to "Все", 1 to "1 подгр.", 2 to "2 подгр.").forEach { (idx, label) ->
                    FilterChip(
                        selected = selectedSubgroup == idx,
                        onClick = {
                            selectedSubgroup = idx
                            repository.setActiveSubgroup(idx)
                            scope.launch {
                                M3GlanceWidget.syncWidgetData(context, targetQuery.trim(), isTeacher)
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Schedule Content Area
        if (selectedPeriodMode == 0) {
            // 3-Day View with Day Selector Pills [ Сегодня | Завтра | Послезавтра ]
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

            Spacer(modifier = Modifier.height(10.dp))

            val targetDate = LocalDate.now().plusDays(selectedDayOffset.toLong()).format(DateTimeFormatter.ISO_DATE)
            val rawLessons = scheduleMap[targetDate] ?: emptyList()
            val lessons = repository.filterLessonsBySubgroup(rawLessons, selectedSubgroup)

            DayScheduleList(
                dateStr = targetDate,
                lessons = lessons,
                expandedLessonSet = expandedLessonSet,
                onToggleExpand = { id ->
                    expandedLessonSet = if (expandedLessonSet.contains(id)) expandedLessonSet - id else expandedLessonSet + id
                }
            )
        } else {
            // Week / Next Week View (Expandable Day blocks, like /week and /next_week in bot)
            val sortedDates = scheduleMap.keys.sorted()
            if (sortedDates.isEmpty() && !isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Расписание на неделю отсутствует", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(sortedDates) { dateStr ->
                        val isDayExpanded = expandedDaySet.contains(dateStr)
                        val rawLessons = scheduleMap[dateStr] ?: emptyList()
                        val lessons = repository.filterLessonsBySubgroup(rawLessons, selectedSubgroup)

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
                                            text = if (lessons.isEmpty()) "Занятий нет (выходной)" else "${lessons.size} пар(ы)",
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
                                            Text(
                                                text = "В этот день занятий не запланировано",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            lessons.forEach { item ->
                                                LessonItemRowView(
                                                    item = item,
                                                    isExpanded = expandedLessonSet.contains(item.id),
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

@Composable
fun DayScheduleList(
    dateStr: String,
    lessons: List<GroupedLessonItem>,
    expandedLessonSet: Set<String>,
    onToggleExpand: (String) -> Unit
) {
    if (lessons.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("🎉 Занятий нет", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Свободный день ($dateStr)", style = MaterialTheme.typography.bodySmall)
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
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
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
                                Text(
                                    text = "▫️ $trackTitle",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val detailMeta = listOfNotNull(
                                    detail.classType,
                                    detail.subgroup?.takeIf { detail.subject != null },
                                    detail.teacher?.let { "👤 $it" },
                                    detail.location?.let { "📍 $it" }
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

/**
 * Screen 2: Classroom Occupancy / Free Classrooms (Свободные аудитории)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OccupancyScreen() {
    val scope = rememberCoroutineScope()
    var buildings by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedBuilding by remember { mutableStateOf("1") }
    var selectedPair by remember { mutableIntStateOf(2) }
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
        Text(
            text = "🏫 Свободные аудитории",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Поиск пустых аудиторий в корпусах ВятГУ для самостоятельной работы и встреч",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Date selector [ Сегодня | Завтра ]
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedDayOffset == 0,
                onClick = { selectedDayOffset = 0 },
                label = { Text("Сегодня") }
            )
            FilterChip(
                selected = selectedDayOffset == 1,
                onClick = { selectedDayOffset = 1 },
                label = { Text("Завтра") }
            )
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
                Text(
                    text = "Ошибка загрузки: $errorMessage",
                    modifier = Modifier.padding(14.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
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
 * Screen 3: Meetings & Common Free Windows Finder (Поиск свободных окон между группами)
 */
@Composable
fun MeetingsScreen() {
    val scope = rememberCoroutineScope()
    var group1 by remember { mutableStateOf("ИВТб-1301-06-00") }
    var group2 by remember { mutableStateOf("ИВТб-1302-06-00") }
    var isLoading by remember { mutableStateOf(false) }
    var freeSlots by remember { mutableStateOf<List<com.m3.widget.glance.data.FreeSlotDTO>>(emptyList()) }
    var statusText by remember { mutableStateOf("Введите две группы для сравнения расписания") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "🤝 Поиск общих окон",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Находит общие свободные пары, когда ни у одной из групп нет занятий",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = group1,
            onValueChange = { group1 = it },
            label = { Text("Первая группа") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = group2,
            onValueChange = { group2 = it },
            label = { Text("Вторая группа") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = {
                scope.launch {
                    isLoading = true
                    statusText = "Поиск взаимных свободных окон..."
                    try {
                        val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                        val resp = TimeSyncBotApiClient.getCommonFreeSlots(
                            groups = listOf(group1.trim(), group2.trim()),
                            date = todayStr
                        )
                        freeSlots = resp.freePairs
                        statusText = if (resp.hasCommonSlots) {
                            "Найдено ${resp.freePairs.size} общих свободных пар!"
                        } else {
                            "Общих свободных окон на сегодня не найдено."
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
            }
            Text("Найти свободные окна")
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
            Text(text = "Общие свободные пары на сегодня:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
 * Screen 4: Settings & Hub (Notifications, Subgroup, SQLite, Backend Health)
 */
@Composable
fun SettingsScreen(repository: ScheduleRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var notifyDaily by remember { mutableStateOf(repository.getNotifyDaily()) }
    var notifyBeforeLesson by remember { mutableStateOf(repository.getNotifyBeforeLesson()) }
    var activeSubgroup by remember { mutableIntStateOf(repository.getActiveSubgroup()) }
    var healthResponse by remember { mutableStateOf<HealthResponse?>(null) }
    var cacheInfo by remember { mutableStateOf(repository.getCacheStatusSummary("STUDENT", "ИВТб-1301-06-00")) }

    LaunchedEffect(Unit) {
        try {
            healthResponse = TimeSyncBotApiClient.getHealth()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "⚙️ Настройки и оповещения",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Notification Section
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "🔔 Уведомления (как в Telegram-боте)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Утренний дайджест пар", fontWeight = FontWeight.Medium)
                        Text("Отправка расписания на день каждое утро в 07:30", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = notifyDaily,
                        onCheckedChange = {
                            notifyDaily = it
                            repository.setNotifyDaily(it)
                            WorkManagerScheduler.scheduleDailySync(context)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Оповещение перед парой", fontWeight = FontWeight.Medium)
                        Text("Напоминание за 15 минут до начала с указанием аудитории", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = notifyBeforeLesson,
                        onCheckedChange = {
                            notifyBeforeLesson = it
                            repository.setNotifyBeforeLesson(it)
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Subgroup Preference Section
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "🎯 Фильтр подгруппы",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Отображать только выбранную подгруппу в расписании и виджете",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Все подгруппы", 1 to "1 подгруппа", 2 to "2 подгруппа").forEach { (idx, label) ->
                        FilterChip(
                            selected = activeSubgroup == idx,
                            onClick = {
                                activeSubgroup = idx
                                repository.setActiveSubgroup(idx)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Backend Health Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "🌐 TimeSyncBot API Статус",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                val health = healthResponse
                if (health != null) {
                    Text("• Сервер: ${health.status} (${health.timestamp})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("• Преподавателей в базе: ${health.teachersCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("• Отслеживаемых групп: ${health.trackedGroupsCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                } else {
                    Text("Проверка связи с https://katze-fra2.meowww.me/api/v1...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // SQLite Cache Info
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "💾 Локальная БД SQLite",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(text = cacheInfo, style = MaterialTheme.typography.bodySmall)

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        scope.launch {
                            val today = LocalDate.now()
                            repository.fetchAndStoreScheduleFor3Days("STUDENT", "ИВТб-1301-06-00", today)
                            cacheInfo = repository.getCacheStatusSummary("STUDENT", "ИВТб-1301-06-00")
                        }
                    }
                ) {
                    Text("Пересинхронизировать SQLite")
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
