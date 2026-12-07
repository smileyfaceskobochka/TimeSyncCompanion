package com.smileyfaceskobochka.timesynccompanion.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/**
 * Behaviour lock for [TimeFormatters]: pair-time parsing/fallbacks, lesson status,
 * the smart current-pair boundary, Russian day headers, API URL normalisation,
 * note timestamps and widget live states — all with an injectable clock/locale/zone.
 */
class TimeFormattersTest {

    private fun lesson(pairNumber: Int, time: String) = GroupedLessonItem(
        id = "item_$pairNumber",
        pairNumber = pairNumber,
        time = time,
        subject = "Математика",
        classType = "Практика",
        location = "Г-201",
        count = 1
    )

    private val lessons = listOf(
        lesson(pairNumber = 1, time = "10:00-11:30"),
        lesson(pairNumber = 3, time = "11:45-13:15")
    )

    @Test
    fun pair_times_parses_range() {
        val range = PairTimes.parse("10:00-11:30", 2)

        assertEquals(LocalTime.of(10, 0) to LocalTime.of(11, 30), range)
        assertEquals(LocalTime.of(10, 0), PairTimes.startOf("10:00-11:30", 2))
    }

    @Test
    fun pair_times_falls_back_by_pair() {
        assertEquals(LocalTime.of(10, 0) to LocalTime.of(11, 30), PairTimes.parse("—", 2))
        assertNull(PairTimes.parse("—", 8))
        // Only a leading "HH:mm" is a start time; a trailing time must not trigger the alarm.
        assertEquals(LocalTime.of(10, 0), PairTimes.startOf("— 11:30", 2))
    }

    @Test
    fun status_break_between_pairs() {
        val status = calculateCurrentLessonStatus(lessons, LocalTime.of(11, 35))

        assertTrue(status.isBreak)
        assertFalse(status.isOngoing)
        assertEquals(10L, status.minutesUntilNext)
    }

    @Test
    fun status_ongoing_at_exact_start() {
        val status = calculateCurrentLessonStatus(lessons, LocalTime.of(10, 0))

        assertTrue(status.isOngoing)
        assertEquals(0f, status.progressPercent, 0.0001f)
        assertEquals(90L, status.minutesLeft)
    }

    @Test
    fun status_finished_after_last_end() {
        val status = calculateCurrentLessonStatus(lessons, LocalTime.of(13, 16))

        assertTrue(status.isAllFinished)
    }

    @Test
    fun smart_pair_boundaries() {
        assertEquals(1, calculateSmartCurrentPair(LocalTime.of(9, 59)))
        assertEquals(2, calculateSmartCurrentPair(LocalTime.of(10, 0)))
        assertEquals(2, calculateSmartCurrentPair(LocalTime.of(11, 39)))
        assertEquals(3, calculateSmartCurrentPair(LocalTime.of(11, 40)))
    }

    @Test
    fun russian_header_uses_russian_month() {
        val header = formatRussianDayHeader("2026-12-07", Locale("ru"))

        assertTrue(header.lowercase().contains("понедельник"))
        assertTrue(header.contains("07.12"))
    }

    @Test
    fun normalize_api_url_adds_scheme_and_trims_slash() {
        assertEquals("https://example.org/api", normalizeApiUrl("example.org/api/"))
        assertEquals("https://example.org/api", normalizeApiUrl("  https://example.org/api/ "))
    }

    @Test
    fun note_time_formats_in_fixed_zone() {
        val text = formatNoteTime(
            "2026-12-07T09:05",
            ZoneId.of("Europe/Moscow"),
            Locale("ru")
        )

        assertTrue(text.contains("09:05"))
        assertTrue(text.contains("дек"))
    }

    @Test
    fun live_state_upcoming_within_30_minutes() {
        assertEquals(LessonLiveState.UPCOMING, computeLiveLessonState("10:00-11:30", LocalTime.of(9, 45)))
        assertEquals(LessonLiveState.NORMAL, computeLiveLessonState("10:00-11:30", LocalTime.of(9, 29)))
    }
}
