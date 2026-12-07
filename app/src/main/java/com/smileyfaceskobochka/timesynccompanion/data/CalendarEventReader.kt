package com.smileyfaceskobochka.timesynccompanion.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Read-only access to the device system calendar for a single day.
 * The TimeSync Companion never writes to the calendar — integration is strictly one-way.
 */
object CalendarEventReader {

    data class CalendarEvent(
        val title: String,
        val startMillis: Long,
        val endMillis: Long,
        val allDay: Boolean,
        val calendarName: String? = null,
        val location: String? = null
    ) {
        fun timeRangeText(): String {
            if (allDay) return "весь день"
            val fmt = DateTimeFormatter.ofPattern("HH:mm")
            val start = Instant.ofEpochMilli(startMillis).atZone(ZoneId.systemDefault()).format(fmt)
            val end = Instant.ofEpochMilli(endMillis).atZone(ZoneId.systemDefault()).format(fmt)
            return "$start–$end"
        }
    }

    fun hasReadPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * All calendar events intersecting [date] (system default timezone), sorted by start time.
     * Returns empty list if permission missing or another error occurs.
     */
    fun getEventsForDay(context: Context, date: LocalDate): List<CalendarEvent> {
        if (!hasReadPermission(context)) return emptyList()

        val zone = ZoneId.systemDefault()
        val dayStartMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEndMillis = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val projection = arrayOf(
            CalendarContract.Instances._ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DTSTART,
            CalendarContract.Instances.DTEND,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.EVENT_LOCATION
        )

        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(dayStartMillis.toString())
            .appendPath(dayEndMillis.toString())
            .build()

        val events = mutableListOf<CalendarEvent>()
        try {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                CalendarContract.Instances.BEGIN + " ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val title = cursor.getString(1) ?: continue
                    val beginCol = cursor.getLong(2)
                    val endCol = cursor.getLong(3)
                    val allDay = cursor.getInt(4) == 1
                    val calName = cursor.getString(7)
                    val location = cursor.getString(8)
                    events.add(
                        CalendarEvent(
                            title = title,
                            startMillis = beginCol,
                            endMillis = endCol,
                            allDay = allDay,
                            calendarName = calName,
                            location = location
                        )
                    )
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return events.sortedBy { it.startMillis }
    }
}
