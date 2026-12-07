package com.smileyfaceskobochka.timesynccompanion.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Pair-time, date/locale, note-time and API-URL helpers shared by the app, the widget
 * and the alarm scheduler.
 *
 * Everything that reads wall-clock time takes it as a parameter so the logic can be
 * tested with a fixed clock; production call sites rely on the defaults.
 */

/**
 * Lifecycle of today's schedule relative to "now", used by the hero status card.
 */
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

/**
 * Live state of a single widget lesson row relative to "now".
 */
enum class LessonLiveState {
    CURRENT,   // Pair is active right now
    UPCOMING,  // Pair starts soon (within 30 mins)
    FINISHED,  // Pair has ended
    NORMAL     // Future pair
}

/**
 * Parses `"HH:mm-HH:mm"` / `"HH:mm — HH:mm"` lesson times.
 *
 * VyatSU reference intervals, same table as the TimeSyncBot server
 * (`core/config.py`: `STANDARD_PAIRS`). There is no 8th pair in the reference
 * schedule, so pair 8 has no fallback.
 */
object PairTimes {

    private val RANGE = Regex("""(\d{1,2}):(\d{2})\s*[-—]\s*(\d{1,2}):(\d{2})""")
    private val LEADING_START = Regex("""^(\d{1,2}):(\d{2})(?!\d)""")

    private val FALLBACK: Map<Int, Pair<LocalTime, LocalTime>> = mapOf(
        1 to (LocalTime.of(8, 20) to LocalTime.of(9, 50)),
        2 to (LocalTime.of(10, 0) to LocalTime.of(11, 30)),
        3 to (LocalTime.of(11, 45) to LocalTime.of(13, 15)),
        4 to (LocalTime.of(14, 0) to LocalTime.of(15, 30)),
        5 to (LocalTime.of(15, 45) to LocalTime.of(17, 15)),
        6 to (LocalTime.of(17, 20) to LocalTime.of(18, 50)),
        7 to (LocalTime.of(18, 55) to LocalTime.of(20, 25))
    )

    fun parse(timeStr: String, pairNumber: Int?): Pair<LocalTime, LocalTime>? {
        RANGE.find(timeStr)?.let { match ->
            val (sh, sm, eh, em) = match.destructured
            val start = toTime(sh, sm)
            val end = toTime(eh, em)
            if (start != null && end != null) return start to end
        }
        return pairNumber?.let { FALLBACK[it] }
    }

    fun startOf(timeStr: String, pairNumber: Int?): LocalTime? {
        // Only the leading token can be the start; a trailing time ("— 11:30") must not
        // schedule the alarm at the end of the pair.
        LEADING_START.find(timeStr.trim())?.let { match ->
            val (h, m) = match.destructured
            toTime(h, m)?.let { return it }
        }
        return pairNumber?.let { FALLBACK[it]?.first }
    }

    private fun toTime(hours: String, minutes: String): LocalTime? {
        val h = hours.toIntOrNull() ?: return null
        val m = minutes.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }
}

/**
 * `"2026-12-07"` → `"Понедельник (07.12)"`, matching the bot header
 * (`core/services.py`: `WEEKDAY_NAMES[...]` + `strftime('%d.%m')`).
 * Falls back to the raw string when the date cannot be parsed.
 */
fun formatRussianDayHeader(dateStr: String, locale: Locale = Locale("ru")): String {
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
        val formatted = date.format(DateTimeFormatter.ofPattern("dd.MM", locale))
        "$dayOfWeekRussian ($formatted)"
    } catch (e: Exception) {
        dateStr
    }
}

/**
 * Trims whitespace and trailing slashes and adds `https://` when no scheme is given.
 */
fun normalizeApiUrl(raw: String): String {
    var clean = raw.trim().trimEnd('/')
    if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
        clean = "https://$clean"
    }
    return clean
}

/**
 * Formats a stored note timestamp (`"2026-12-07T09:05"`) as `"7 дек. • 09:05"`.
 * Offset-bearing timestamps are converted to [zone]; local ones are shown as-is.
 */
fun formatNoteTime(
    iso: String,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale("ru")
): String {
    val formatter = DateTimeFormatter.ofPattern("d MMM • HH:mm", locale)
    return try {
        val offset = runCatching { OffsetDateTime.parse(iso) }.getOrNull()
        if (offset != null) {
            offset.atZoneSameInstant(zone).format(formatter)
        } else {
            LocalDateTime.parse(iso).format(formatter)
        }
    } catch (e: Exception) {
        iso
    }
}

fun calculateCurrentLessonStatus(
    lessons: List<GroupedLessonItem>,
    now: LocalTime = LocalTime.now()
): CurrentLessonStatus {
    if (lessons.isEmpty()) return CurrentLessonStatus(isNoLessons = true)

    val timedLessons = lessons.mapNotNull { l ->
        val pairTimes = PairTimes.parse(l.time, l.pairNumber)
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

fun calculateSmartCurrentPair(now: LocalTime = LocalTime.now()): Int {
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
 * Whether this widget lesson row is running right now or starts within 30 minutes.
 */
fun computeLiveLessonState(
    timeStr: String,
    now: LocalTime = LocalTime.now()
): LessonLiveState {
    val (start, end) = PairTimes.parse(timeStr, null) ?: return LessonLiveState.NORMAL
    return when {
        !now.isBefore(start) && !now.isAfter(end) -> LessonLiveState.CURRENT
        now.isBefore(start) && now.isAfter(start.minusMinutes(30)) -> LessonLiveState.UPCOMING
        now.isAfter(end) -> LessonLiveState.FINISHED
        else -> LessonLiveState.NORMAL
    }
}

/**
 * Widget display helpers: short weekday tab label and the "Понедельник • 07 декабря"
 * header. Kept internal — the public formatter surface above is intentionally small.
 */
internal fun formatWidgetShortWeekday(date: LocalDate): String {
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

internal fun formatWidgetHeaderDate(date: LocalDate): String {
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
