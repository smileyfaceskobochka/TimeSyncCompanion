package com.m3.widget.glance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m3.widget.glance.data.CurriculumRecord
import com.m3.widget.glance.data.ScheduleRepository
import com.m3.widget.glance.data.TimeSyncBotApiClient
import com.m3.widget.glance.widget.M3GlanceWidget
import com.m3.widget.glance.worker.WorkManagerScheduler
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                MainScreen()
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { ScheduleRepository(context) }

    var isTeacher by remember { mutableStateOf(false) }
    var targetQuery by remember { mutableStateOf("ИВТб-1301-06-00") }
    var isLoading by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Готов к синхронизации с API и SQLite") }
    var cacheSummary by remember { mutableStateOf("") }
    var searchSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var curricula by remember { mutableStateOf<List<CurriculumRecord>>(emptyList()) }

    fun refreshCacheStatus() {
        val screen = if (isTeacher) "TEACHER" else "STUDENT"
        cacheSummary = repository.getCacheStatusSummary(screen, targetQuery.trim())
    }

    LaunchedEffect(isTeacher, targetQuery) {
        refreshCacheStatus()
        if (targetQuery.trim().length >= 2) {
            try {
                searchSuggestions = if (isTeacher) {
                    TimeSyncBotApiClient.searchTeachers(targetQuery.trim()).take(5)
                } else {
                    TimeSyncBotApiClient.searchGroups(targetQuery.trim()).take(5)
                }
            } catch (e: Exception) {
                searchSuggestions = emptyList()
            }
        } else {
            searchSuggestions = emptyList()
        }
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = "TimeSyncBot Glance Hub",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Teacher vs Group Mode Selector
            Row(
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
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Query Input
            OutlinedTextField(
                value = targetQuery,
                onValueChange = { targetQuery = it },
                label = { Text(if (isTeacher) "ФИО преподавателя" else "Название группы") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            // Autocomplete suggestions
            if (searchSuggestions.isNotEmpty() && searchSuggestions.firstOrNull() != targetQuery) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    searchSuggestions.take(3).forEach { suggestion ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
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

            Spacer(modifier = Modifier.height(16.dp))

            // Sync Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            isLoading = true
                            statusText = "Загрузка 3 дней расписания в локальную SQLite..."
                            try {
                                val screen = if (isTeacher) "TEACHER" else "STUDENT"
                                M3GlanceWidget.syncWidgetData(
                                    context = context,
                                    targetName = targetQuery.trim(),
                                    isTeacher = isTeacher
                                )
                                WorkManagerScheduler.scheduleDailySync(context)
                                refreshCacheStatus()
                                statusText = "✅ Расписание на 3 дня сохранено в SQLite и отображено в виджете!"
                                if (isTeacher) {
                                    val curr = TimeSyncBotApiClient.getTeacherCurriculum(targetQuery.trim())
                                    curricula = curr.curriculum
                                } else {
                                    curricula = emptyList()
                                }
                            } catch (e: Exception) {
                                statusText = "❌ Ошибка: ${e.localizedMessage}"
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !isLoading && targetQuery.isNotBlank()
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.height(18.dp).width(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Обновить 3 дня (SQLite)")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // SQLite Storage Info Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Column {
                        Text(
                            text = "Локальная база SQLite (автообновление каждый день)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (cacheSummary.isNotBlank()) cacheSummary else "Проверка базы данных...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Status Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Curriculum Records section (for teachers)
            if (curricula.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "📑 Учебные планы (${curricula.size} отчётов в ВятГУ):",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(curricula.take(10)) { c ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = c.department,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = c.htmlUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
