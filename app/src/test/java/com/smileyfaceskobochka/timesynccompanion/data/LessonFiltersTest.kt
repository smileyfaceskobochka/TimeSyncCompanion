package com.smileyfaceskobochka.timesynccompanion.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Behaviour lock for [LessonFilters]: the subgroup filter and tracked-subject pinning
 * extracted from ScheduleRepository, plus the screen gate that keeps teacher schedules
 * free of student-only pinning.
 */
class LessonFiltersTest {

    private fun lesson(
        id: String = "item_1",
        subject: String,
        details: List<SubgroupDetail> = emptyList(),
        secondaryInfo: String? = null,
        location: String? = null,
        count: Int = 1
    ) = GroupedLessonItem(
        id = id,
        pairNumber = 1,
        time = "09:00-10:30",
        subject = subject,
        classType = "Практика",
        location = location,
        secondaryInfo = secondaryInfo,
        count = count,
        details = details
    )

    private fun detail(subgroup: String?, subject: String? = null, location: String? = null) =
        SubgroupDetail(
            subgroup = subgroup,
            teacher = null,
            location = location,
            classType = "Практика",
            subject = subject
        )

    @Test
    fun subgroup_zero_returns_input_unchanged() {
        val input = listOf(lesson(subject = "Математика", details = listOf(detail("02"))))

        val result = LessonFilters.filterBySubgroup(input, preferredSubgroup = 0)

        assertSame(input, result)
    }

    @Test
    fun subgroup_keeps_items_without_details() {
        val input = listOf(lesson(id = "plain", subject = "Математика"))

        val result = LessonFilters.filterBySubgroup(input, preferredSubgroup = 1)

        assertEquals(1, result.size)
        assertEquals("plain", result.first().id)
        assertTrue(result.first().details.isEmpty())
    }

    @Test
    fun subgroup_keeps_null_subgroup_details() {
        val input = listOf(lesson(subject = "Математика", details = listOf(detail(null))))

        val result = LessonFilters.filterBySubgroup(input, preferredSubgroup = 1)

        assertEquals(1, result.size)
        assertEquals(1, result.first().details.size)
    }

    @Test
    fun subgroup_matches_padded_subgroup() {
        val input = listOf(
            lesson(
                subject = "По выбору (2 напр.)",
                details = listOf(
                    detail("01", subject = "Математика"),
                    detail("02", subject = "Физика")
                ),
                count = 2
            )
        )

        val result = LessonFilters.filterBySubgroup(input, preferredSubgroup = 1)

        assertEquals(1, result.size)
        assertEquals(1, result.first().details.size)
        assertEquals("01", result.first().details.first().subgroup)
        assertEquals(1, result.first().count)
    }

    @Test
    fun subgroup_multi_subject_rewrites_title() {
        val input = listOf(
            lesson(
                subject = "По выбору (2 напр.)",
                details = listOf(
                    detail(null, subject = "Математика"),
                    detail(null, subject = "Физика")
                ),
                secondaryInfo = "Математика • Физика",
                count = 2
            )
        )

        val result = LessonFilters.filterBySubgroup(input, preferredSubgroup = 1)

        assertEquals(1, result.size)
        assertEquals("По выбору (2 напр.)", result.first().subject)
        assertEquals("Математика • Физика", result.first().secondaryInfo)
    }

    @Test
    fun pinning_keeps_non_matching_cards() {
        val input = listOf(
            lesson(
                subject = "Химия",
                details = listOf(detail(null, subject = "Химия")),
                secondaryInfo = "Иванов И.И."
            )
        )

        val result = LessonFilters.pinTrackedSubjects(input, tracked = setOf("Математика"))

        assertEquals(1, result.size)
        assertEquals("Химия", result.first().subject)
        assertEquals("Иванов И.И.", result.first().secondaryInfo)
    }

    @Test
    fun pinning_renames_shortlist_card() {
        val input = listOf(
            lesson(
                subject = "По выбору (2 напр.)",
                details = listOf(
                    detail(null, subject = "Математика"),
                    detail(null, subject = "Физика")
                ),
                secondaryInfo = "Математика • Физика",
                count = 2
            )
        )

        val result = LessonFilters.pinTrackedSubjects(input, tracked = setOf("физика"))

        assertEquals(1, result.size)
        assertEquals("Физика", result.first().subject)
        assertEquals(null, result.first().secondaryInfo)
    }

    @Test
    fun teacher_screen_ignores_tracked() {
        val input = listOf(
            lesson(
                subject = "По выбору (2 напр.)",
                details = listOf(
                    detail(null, subject = "Математика"),
                    detail(null, subject = "Физика")
                ),
                secondaryInfo = "Математика • Физика",
                count = 2
            )
        )

        val result = LessonFilters.apply(
            lessons = input,
            screen = "TEACHER",
            subgroup = 1,
            tracked = setOf("Физика")
        )

        assertEquals("По выбору (2 напр.)", result.first().subject)
        assertEquals("Математика • Физика", result.first().secondaryInfo)
    }

    @Test
    fun teacher_screen_ignores_subgroup() {
        // Teacher cards carry the real group name in details[].subgroup, so the digit
        // substring match of a saved student subgroup can wipe them out.
        val teacherCard = lesson(
            subject = "Математика",
            details = listOf(
                detail("ИВТб-1301-06-00", subject = "Математика", location = "Г-201")
            ),
            secondaryInfo = "Иванов И.И.",
            location = "Г-201"
        )

        val result = LessonFilters.apply(
            lessons = listOf(teacherCard),
            screen = "TEACHER",
            subgroup = 2,
            tracked = emptySet()
        )

        assertEquals(1, result.size)
        assertEquals(teacherCard, result.single())
    }

    @Test
    fun student_screen_pins() {
        val shortlist = lesson(
            id = "shortlist",
            subject = "По выбору (2 напр.)",
            details = listOf(
                detail(null, subject = "Математика"),
                detail(null, subject = "Физика")
            ),
            secondaryInfo = "Математика • Физика",
            count = 2
        )
        // A card from another subgroup: the student filter must still drop it, so
        // deleting the subgroup stage from apply() also fails this test.
        val otherSubgroup = lesson(
            id = "subgroup_2",
            subject = "Латынь",
            details = listOf(detail("02", subject = "Латынь"))
        )

        val result = LessonFilters.apply(
            lessons = listOf(shortlist, otherSubgroup),
            screen = "STUDENT",
            subgroup = 1,
            tracked = setOf("Физика")
        )

        assertEquals(1, result.size)
        assertEquals("shortlist", result.single().id)
        assertEquals("Физика", result.single().subject)
        assertEquals(null, result.single().secondaryInfo)
    }
}
