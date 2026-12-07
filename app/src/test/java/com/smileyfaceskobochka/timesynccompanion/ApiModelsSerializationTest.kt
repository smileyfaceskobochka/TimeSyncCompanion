package com.smileyfaceskobochka.timesynccompanion

import com.smileyfaceskobochka.timesynccompanion.data.GroupedLessonItem
import com.smileyfaceskobochka.timesynccompanion.data.StudentScheduleResponse
import com.smileyfaceskobochka.timesynccompanion.data.SubgroupDetail
import com.smileyfaceskobochka.timesynccompanion.data.TeacherScheduleResponse
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ApiModelsSerializationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun testStudentSchedule3DaysDeserialization() {
        val payload = """
        {
          "group": "ИВТб-1301-06-00",
          "start_date": "2026-10-11",
          "days": 3,
          "schedule": [
            {
              "date": "2026-10-11",
              "predicted": false,
              "lessons": []
            },
            {
              "date": "2026-10-12",
              "predicted": false,
              "lessons": [
                {
                  "pair_number": 2,
                  "start_time": "10:00",
                  "end_time": "11:30",
                  "subject": "Программирование",
                  "class_type": "Лабораторная работа",
                  "teacher": "Долженкова М.Л.",
                  "building": "1",
                  "room": "109",
                  "subgroup": 1
                },
                {
                  "pair_number": 2,
                  "start_time": "10:00",
                  "end_time": "11:30",
                  "subject": "Информатика",
                  "class_type": "Лабораторная работа",
                  "teacher": "Коржавина А.С.",
                  "building": "1",
                  "room": "224",
                  "subgroup": 2
                }
              ]
            },
            {
              "date": "2026-10-13",
              "predicted": false,
              "lessons": [
                {
                  "pair_number": 3,
                  "start_time": "11:45",
                  "end_time": "13:15",
                  "subject": "Концепции современного естествознания: химия и биология",
                  "class_type": "Лекция",
                  "teacher": "Ходырев Г.Н.",
                  "building": "2",
                  "room": "209",
                  "subgroup": null
                }
              ]
            }
          ]
        }
        """.trimIndent()

        val parsed = json.decodeFromString<StudentScheduleResponse>(payload)
        assertEquals("ИВТб-1301-06-00", parsed.group)
        assertEquals(3, parsed.days)
        assertEquals(3, parsed.schedule.size)
        assertEquals(0, parsed.schedule[0].lessons.size)
        assertEquals(2, parsed.schedule[1].lessons.size)
        assertEquals("Программирование", parsed.schedule[1].lessons[0].subject)
        assertEquals(1, parsed.schedule[2].lessons.size)
    }

    @Test
    fun testTeacherScheduleDeserialization() {
        val payload = """
        {
          "teacher": "Долженкова М.Л.",
          "department": "Кафедра электронных вычислительных машин (ОРУ)",
          "start_date": "2026-10-11",
          "days": 3,
          "schedule": [
            { "date": "2026-10-11", "lessons": [] },
            { "date": "2026-10-12", "lessons": [] },
            { "date": "2026-10-13", "lessons": [] }
          ]
        }
        """.trimIndent()

        val parsed = json.decodeFromString<TeacherScheduleResponse>(payload)
        assertEquals("Долженкова М.Л.", parsed.teacher)
        assertEquals(3, parsed.schedule.size)
    }

    @Test
    fun testGroupedLessonRoundTrip() {
        val item = GroupedLessonItem(
            id = "item_2_0",
            pairNumber = 2,
            time = "10:00-11:30",
            subject = "Программирование",
            classType = "Лабораторная работа",
            location = "1-109",
            secondaryInfo = "Долженкова М.Л.",
            count = 2,
            details = listOf(
                SubgroupDetail("1 подгр.", "Долженкова М.Л.", "1-109", "Лабораторная работа"),
                SubgroupDetail("2 подгр.", "Коржавина А.С.", "1-224", "Лабораторная работа")
            )
        )

        val encoded = json.encodeToString(listOf(item))
        val decoded = json.decodeFromString<List<GroupedLessonItem>>(encoded)

        assertEquals(1, decoded.size)
        assertEquals("item_2_0", decoded[0].id)
        assertEquals(2, decoded[0].pairNumber)
        assertEquals(2, decoded[0].details.size)
    }

    @Test
    fun testMultiTrackElectiveGroupingRoundTrip() {
        val electiveItem = GroupedLessonItem(
            id = "item_2_0",
            pairNumber = 2,
            time = "10:00-11:30",
            subject = "По выбору (3 напр.)",
            classType = "Лекция",
            location = null,
            secondaryInfo = "Разработка Web-приложений • Проектирование систем на ПЛИС • ООАиП",
            count = 3,
            details = listOf(
                SubgroupDetail(
                    subgroup = null,
                    teacher = "Болотов Ф.Е.",
                    location = "1-126",
                    classType = "Лекция",
                    subject = "Разработка Web-приложений"
                ),
                SubgroupDetail(
                    subgroup = null,
                    teacher = "Крутиков А.К.",
                    location = "1-312",
                    classType = "Лекция",
                    subject = "Проектирование систем на ПЛИС"
                ),
                SubgroupDetail(
                    subgroup = null,
                    teacher = "Левина В.Г.",
                    location = "2-202",
                    classType = "Лекция",
                    subject = "Объектно-ориентированный анализ и проектирование"
                )
            )
        )

        val encoded = json.encodeToString(listOf(electiveItem))
        val decoded = json.decodeFromString<List<GroupedLessonItem>>(encoded)

        assertEquals(1, decoded.size)
        val first = decoded[0]
        assertEquals(3, first.count)
        assertEquals(3, first.details.size)
        assertEquals("Разработка Web-приложений", first.details[0].subject)
        assertEquals("Болотов Ф.Е.", first.details[0].teacher)
        assertEquals("1-126", first.details[0].location)
    }
}
