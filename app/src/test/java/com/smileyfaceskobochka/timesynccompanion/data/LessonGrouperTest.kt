package com.smileyfaceskobochka.timesynccompanion.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Behaviour lock for [LessonGrouper]: the grouping logic extracted from
 * ScheduleRepository must behave exactly as before the move, while subject/teacher
 * cleanup also recovers teacher initials encoded in the subject line.
 */
class LessonGrouperTest {

    @Test
    fun cleanSubject_keeps_explicit_teacher() {
        val (subject, teacher) = LessonGrouper.cleanSubjectAndTeacher(
            rawSubject = "  Математика  ",
            rawTeacher = "  Иванов И.И.  "
        )

        assertEquals("Математика", subject)
        assertEquals("Иванов И.И.", teacher)
    }

    @Test
    fun cleanSubject_strips_trailing_quotes_and_dots() {
        val (subject, teacher) = LessonGrouper.cleanSubjectAndTeacher(
            rawSubject = "Математика. \"",
            rawTeacher = null
        )

        assertEquals("Математика", subject)
        assertNull(teacher)
    }

    @Test
    fun cleanSubject_extracts_trailing_initials() {
        val (subject, teacher) = LessonGrouper.cleanSubjectAndTeacher(
            rawSubject = "Математика Иванов И.И.",
            rawTeacher = null
        )

        assertEquals("Иванов И.И.", teacher)
        assertEquals("Математика", subject)
    }

    @Test
    fun cleanSubject_extracts_spaced_initials() {
        val (subject, teacher) = LessonGrouper.cleanSubjectAndTeacher(
            rawSubject = "Физика Петров И. И.",
            rawTeacher = null
        )

        assertEquals("Петров И. И.", teacher)
        assertEquals("Физика", subject)
    }

    @Test
    fun cleanSubject_without_teacher_returns_null_teacher() {
        val (subject, teacher) = LessonGrouper.cleanSubjectAndTeacher(
            rawSubject = "Математика",
            rawTeacher = null
        )

        assertEquals("Математика", subject)
        assertNull(teacher)
    }

    @Test
    fun cleanSubject_keeps_trailing_quote_cleanup() {
        val (subject, teacher) = LessonGrouper.cleanSubjectAndTeacher(
            rawSubject = "Математика \"Иванов И.И.\"",
            rawTeacher = null
        )

        assertEquals("Иванов И.И.", teacher)
        assertEquals("Математика", subject)
    }

    @Test
    fun student_two_subgroups_same_pair_become_one_card() {
        val lessons = listOf(
            StudentLesson(
                pairNumber = 2,
                startTime = "10:00",
                endTime = "11:30",
                subject = "Математика",
                classType = "Лабораторная работа",
                teacher = "Иванов И.И.",
                building = "1",
                room = "109",
                subgroup = 1
            ),
            StudentLesson(
                pairNumber = 2,
                startTime = "10:00",
                endTime = "11:30",
                subject = "Математика",
                classType = "Лабораторная работа",
                teacher = "Иванов И.И.",
                building = "1",
                room = "224",
                subgroup = 2
            )
        )

        val grouped = LessonGrouper.groupStudentLessons(lessons)

        assertEquals(1, grouped.size)
        val item = grouped.single()
        assertEquals("item_2_0", item.id)
        assertEquals(2, item.pairNumber)
        assertEquals("10:00-11:30", item.time)
        assertEquals("Математика", item.subject)
        assertEquals(2, item.count)
        assertEquals(2, item.details.size)
        assertEquals(listOf("1 подгр.", "2 подгр."), item.details.map { it.subgroup })
        assertTrue(item.details.all { it.teacher == "Иванов И.И." })
        assertNull(item.location)
    }

    @Test
    fun student_two_subjects_same_pair_are_elective() {
        val lessons = listOf(
            StudentLesson(
                pairNumber = 2,
                startTime = "10:00",
                endTime = "11:30",
                subject = "Информатика",
                classType = "Лекция",
                teacher = "Петров П.П."
            ),
            StudentLesson(
                pairNumber = 2,
                startTime = "10:00",
                endTime = "11:30",
                subject = "Программирование",
                classType = "Лекция",
                teacher = "Сидоров С.С."
            )
        )

        val grouped = LessonGrouper.groupStudentLessons(lessons)

        assertEquals(1, grouped.size)
        val item = grouped.single()
        assertEquals("По выбору (2 напр.)", item.subject)
        assertEquals("Информатика • Программирование", item.secondaryInfo)
        assertEquals("Лекция", item.classType)
        assertEquals(2, item.count)
    }

    @Test
    fun teacher_lessons_group_by_pair_and_keep_groups() {
        val lessons = listOf(
            TeacherLesson(
                pairNumber = 3,
                startTime = "12:00",
                endTime = "13:30",
                subject = "Базы данных",
                classType = "Лекция",
                building = "1",
                room = "109",
                groupName = "ПИ-21-1"
            ),
            TeacherLesson(
                pairNumber = 3,
                startTime = "12:00",
                endTime = "13:30",
                subject = "Базы данных",
                classType = "Лекция",
                building = "1",
                room = "109",
                groupName = "ПИ-21-2"
            )
        )

        val grouped = LessonGrouper.groupTeacherLessons(lessons)

        assertEquals(1, grouped.size)
        val item = grouped.single()
        assertEquals("Базы данных", item.subject)
        assertEquals("1-109", item.location)
        assertEquals("2 групп(ы)", item.secondaryInfo)
        assertEquals(2, item.count)
        assertEquals(listOf("ПИ-21-1", "ПИ-21-2"), item.details.map { it.subgroup })
        assertTrue(item.details.all { it.teacher == null })
    }

    @Test
    fun empty_input_returns_empty() {
        assertTrue(LessonGrouper.groupTeacherLessons(emptyList()).isEmpty())
        assertTrue(LessonGrouper.groupStudentLessons(emptyList()).isEmpty())
    }
}
