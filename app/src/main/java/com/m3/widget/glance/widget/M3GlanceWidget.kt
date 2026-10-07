package com.m3.widget.glance.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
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
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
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
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.m3.widget.glance.MainActivity
import com.m3.widget.glance.data.TimeSyncBotApiClient
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class WidgetLessonItem(
    val pairNumber: Int?,
    val time: String,
    val subject: String,
    val classType: String?,
    val location: String?,
    val groupOrTeacher: String?
)

/**
 * Material 3 Jetpack Glance Curriculum & Schedule Widget.
 * Fetches real academic schedule and curriculum from TimeSyncBot REST API.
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
        val KEY_TARGET_TYPE = stringPreferencesKey("target_type") // "TEACHER" or "GROUP"
        val KEY_TARGET_NAME = stringPreferencesKey("target_name") // e.g. "Долженкова М.Л."
        val KEY_SUBTITLE = stringPreferencesKey("subtitle")
        val KEY_DATE_STR = stringPreferencesKey("date_str")
        val KEY_LESSONS_JSON = stringPreferencesKey("lessons_json")
        val KEY_STATUS_MSG = stringPreferencesKey("status_msg")

        private val json = Json { ignoreUnknownKeys = true }

        suspend fun syncWidgetData(
            context: Context,
            targetName: String,
            isTeacher: Boolean = true
        ) {
            val type = if (isTeacher) "TEACHER" else "GROUP"
            try {
                val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                val items = mutableListOf<WidgetLessonItem>()
                var subtitle = ""

                if (isTeacher) {
                    val resp = TimeSyncBotApiClient.getTeacherSchedule(targetName, days = 2)
                    subtitle = resp.department ?: "ВятГУ"
                    // Get today's lessons, or tomorrow's if today is empty
                    val daySchedule = resp.schedule.firstOrNull { it.lessons.isNotEmpty() }
                        ?: resp.schedule.firstOrNull()

                    daySchedule?.lessons?.forEach { l ->
                        val loc = when {
                            l.building != null && l.room != null -> "${l.building}-${l.room}"
                            l.room != null -> "ауд. ${l.room}"
                            else -> null
                        }
                        val timeStr = if (l.startTime != null && l.endTime != null) {
                            "${l.startTime}-${l.endTime}"
                        } else l.startTime ?: ""

                        items.add(
                            WidgetLessonItem(
                                pairNumber = l.pairNumber,
                                time = timeStr,
                                subject = l.subject,
                                classType = l.classType,
                                location = loc,
                                groupOrTeacher = l.groupName
                            )
                        )
                    }
                } else {
                    val resp = TimeSyncBotApiClient.getGroupSchedule(targetName, days = 2)
                    subtitle = "Группа $targetName"
                    val daySchedule = resp.schedule.firstOrNull { it.lessons.isNotEmpty() }
                        ?: resp.schedule.firstOrNull()

                    daySchedule?.lessons?.forEach { l ->
                        val loc = when {
                            l.building != null && l.room != null -> "${l.building}-${l.room}"
                            l.room != null -> "ауд. ${l.room}"
                            else -> null
                        }
                        items.add(
                            WidgetLessonItem(
                                pairNumber = l.pairNumber,
                                time = "${l.startTime}-${l.endTime}",
                                subject = l.subject,
                                classType = l.classType,
                                location = loc,
                                groupOrTeacher = l.teacher
                            )
                        )
                    }
                }

                val itemsJson = json.encodeToString(items)
                val manager = GlanceAppWidgetManager(context)
                val glanceIds = manager.getGlanceIds(M3GlanceWidget::class.java)

                glanceIds.forEach { glanceId ->
                    updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                        prefs.toMutablePreferences().apply {
                            this[KEY_TARGET_TYPE] = type
                            this[KEY_TARGET_NAME] = targetName
                            this[KEY_SUBTITLE] = subtitle
                            this[KEY_DATE_STR] = today
                            this[KEY_LESSONS_JSON] = itemsJson
                            this[KEY_STATUS_MSG] = if (items.isEmpty()) "Пар нет 🎉" else "Пар: ${items.size}"
                        }
                    }
                }
                M3GlanceWidget().updateAll(context)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                val prefs = currentState<Preferences>()
                val targetName = prefs[KEY_TARGET_NAME] ?: "Долженкова М.Л."
                val targetType = prefs[KEY_TARGET_TYPE] ?: "TEACHER"
                val subtitle = prefs[KEY_SUBTITLE] ?: "Кафедра ЭВМ / Центр ИИ"
                val dateStr = prefs[KEY_DATE_STR] ?: LocalDate.now().toString()
                val statusMsg = prefs[KEY_STATUS_MSG] ?: "Расписание ВятГУ"
                val rawJson = prefs[KEY_LESSONS_JSON]

                val lessons = try {
                    if (!rawJson.isNullOrBlank()) {
                        json.decodeFromString<List<WidgetLessonItem>>(rawJson)
                    } else emptyList()
                } catch (e: Exception) {
                    emptyList()
                }

                WidgetLayout(
                    targetName = targetName,
                    targetType = targetType,
                    subtitle = subtitle,
                    dateStr = dateStr,
                    statusMsg = statusMsg,
                    lessons = lessons
                )
            }
        }
    }

    @Composable
    private fun WidgetLayout(
        targetName: String,
        targetType: String,
        subtitle: String,
        dateStr: String,
        statusMsg: String,
        lessons: List<WidgetLessonItem>
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(24.dp)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                // Top Header Row
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Type Badge
                    Box(
                        modifier = GlanceModifier
                            .background(GlanceTheme.colors.primaryContainer)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (targetType == "TEACHER") "👨‍🏫 ПРЕПОДАВАТЕЛЬ" else "🎓 ГРУППА",
                            style = TextStyle(
                                color = GlanceTheme.colors.onPrimaryContainer,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    // Refresh Button
                    Button(
                        text = "🔄",
                        onClick = actionRunCallback<RefreshScheduleAction>(),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = GlanceTheme.colors.secondaryContainer,
                            contentColor = GlanceTheme.colors.onSecondaryContainer
                        ),
                        modifier = GlanceModifier.cornerRadius(12.dp)
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Title & Subtitle
                Text(
                    text = targetName,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )

                Text(
                    text = subtitle,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )

                Spacer(modifier = GlanceModifier.height(8.dp))

                // Lesson List or Empty State
                if (lessons.isEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(GlanceTheme.colors.surfaceVariant)
                            .cornerRadius(16.dp)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "🎉 На сегодня пар нет!",
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            Text(
                                text = "Нажмите 🔄 для синхронизации",
                                style = TextStyle(
                                    color = GlanceTheme.colors.outline,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    ) {
                        items(lessons) { item ->
                            LessonRow(item)
                            Spacer(modifier = GlanceModifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun LessonRow(item: WidgetLessonItem) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(14.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pair Number & Time
            Column(
                modifier = GlanceModifier.width(60.dp),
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

            Spacer(modifier = GlanceModifier.width(8.dp))

            // Subject and meta
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = item.subject,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )

                val details = listOfNotNull(
                    item.classType,
                    item.location?.let { "📍 $it" }
                ).joinToString(" | ")

                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Action Callback when the user taps 🔄 Refresh inside the widget.
 */
class RefreshScheduleAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val prefs = androidx.glance.appwidget.state.getAppWidgetState(
            context,
            PreferencesGlanceStateDefinition,
            glanceId
        )
        val targetName = prefs[M3GlanceWidget.KEY_TARGET_NAME] ?: "Долженкова М.Л."
        val isTeacher = (prefs[M3GlanceWidget.KEY_TARGET_TYPE] ?: "TEACHER") == "TEACHER"

        M3GlanceWidget.syncWidgetData(context, targetName, isTeacher)
    }
}

/**
 * Standard Glance Receiver registered in AndroidManifest.xml
 */
class M3GlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = M3GlanceWidget()
}
