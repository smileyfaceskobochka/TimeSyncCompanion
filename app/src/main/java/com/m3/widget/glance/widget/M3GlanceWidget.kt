package com.m3.widget.glance.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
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

/**
 * Modern Material 3 interactive Home Screen Widget using Jetpack Glance.
 *
 * Demonstrates:
 * - GlanceTheme with Material You dynamic color system.
 * - Responsive SizeMode.Responsive with Small, Medium, and Large breakpoints.
 * - Interactive actionRunCallback for in-widget state mutations without opening the app.
 * - Native NDK/C++ integration via JNI.
 */
class M3GlanceWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    // Responsive breakpoints: 2x2, 4x2, 4x4
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(120.dp, 100.dp), // Compact / 2x2
            DpSize(250.dp, 100.dp), // Medium / 4x2
            DpSize(250.dp, 250.dp)  // Expanded / 4x4
        )
    )

    companion object {
        val KEY_COUNTER = intPreferencesKey("widget_counter")
        val KEY_TITLE = stringPreferencesKey("widget_title")
        val KEY_SUBTITLE = stringPreferencesKey("widget_subtitle")
        val KEY_LAST_UPDATED = stringPreferencesKey("widget_last_updated")

        suspend fun updateWidget(
            context: Context,
            title: String? = null,
            subtitle: String? = null
        ) {
            val widget = M3GlanceWidget()
            val glanceIds = androidx.glance.appwidget.GlanceAppWidgetManager(context)
                .getGlanceIds(M3GlanceWidget::class.java)

            glanceIds.forEach { glanceId ->
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                    prefs.toMutablePreferences().apply {
                        title?.let { this[KEY_TITLE] = it }
                        subtitle?.let { this[KEY_SUBTITLE] = it }
                    }
                }
            }
            widget.updateAll(context)
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val nativeGreeting = try {
            NativeWidgetDataProvider.getNativeGreeting()
        } catch (e: Throwable) {
            "Material 3 Glance Widget"
        }

        provideContent {
            GlanceTheme {
                val prefs = currentState<Preferences>()
                val counter = prefs[KEY_COUNTER] ?: 0
                val title = prefs[KEY_TITLE] ?: "M3 Ambient Hub"
                val subtitle = prefs[KEY_SUBTITLE] ?: nativeGreeting

                WidgetRoot(
                    title = title,
                    subtitle = subtitle,
                    counter = counter
                )
            }
        }
    }

    @Composable
    private fun WidgetRoot(
        title: String,
        subtitle: String,
        counter: Int
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(24.dp)
                .padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.Start
            ) {
                // Header badge
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.Start
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(GlanceTheme.colors.primaryContainer)
                            .cornerRadius(12.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "M3 GLANCE",
                            style = TextStyle(
                                color = GlanceTheme.colors.onPrimaryContainer,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Text(
                        text = "Count: $counter",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                // Title
                Text(
                    text = title,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )

                // Subtitle / Native info
                Text(
                    text = subtitle,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp
                    ),
                    maxLines = 2
                )

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Interactive Action Buttons
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        text = "Reset",
                        onClick = actionRunCallback<ResetCounterAction>(),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = GlanceTheme.colors.secondaryContainer,
                            contentColor = GlanceTheme.colors.onSecondaryContainer
                        ),
                        modifier = GlanceModifier.cornerRadius(16.dp)
                    )

                    Spacer(modifier = GlanceModifier.width(8.dp))

                    Button(
                        text = "+1 Tap",
                        onClick = actionRunCallback<IncrementCounterAction>(),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = GlanceTheme.colors.primary,
                            contentColor = GlanceTheme.colors.onPrimary
                        ),
                        modifier = GlanceModifier.cornerRadius(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Action Callback for in-widget increment without waking the main Activity.
 */
class IncrementCounterAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                val current = this[M3GlanceWidget.KEY_COUNTER] ?: 0
                this[M3GlanceWidget.KEY_COUNTER] = current + 1
            }
        }
        M3GlanceWidget().update(context, glanceId)
    }
}

/**
 * Action Callback for resetting counter.
 */
class ResetCounterAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                this[M3GlanceWidget.KEY_COUNTER] = 0
            }
        }
        M3GlanceWidget().update(context, glanceId)
    }
}

/**
 * Standard Glance AppWidgetReceiver registered in AndroidManifest.xml
 */
class M3GlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = M3GlanceWidget()
}
