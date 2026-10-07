package com.m3.widget.glance.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CurriculumRecord(
    @SerialName("html_url") val htmlUrl: String,
    @SerialName("xml_url") val xmlUrl: String? = null,
    val department: String
)

@Serializable
data class TeacherCurriculumResponse(
    val teacher: String,
    val department: String? = null,
    val curriculum: List<CurriculumRecord> = emptyList(),
    val count: Int = 0
)

@Serializable
data class TeacherLesson(
    val date: String,
    @SerialName("pair_number") val pairNumber: Int? = null,
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    val subject: String,
    @SerialName("class_type") val classType: String? = null,
    val building: String? = null,
    val room: String? = null,
    @SerialName("group_name") val groupName: String? = null
)

@Serializable
data class TeacherDaySchedule(
    val date: String,
    val lessons: List<TeacherLesson> = emptyList()
)

@Serializable
data class TeacherScheduleResponse(
    val teacher: String,
    val department: String? = null,
    @SerialName("start_date") val startDate: String,
    val days: Int,
    val schedule: List<TeacherDaySchedule> = emptyList()
)

@Serializable
data class StudentLesson(
    @SerialName("pair_number") val pairNumber: Int,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String,
    val subject: String,
    @SerialName("class_type") val classType: String? = null,
    val teacher: String? = null,
    val building: String? = null,
    val room: String? = null,
    val subgroup: Int? = null
)

@Serializable
data class StudentDaySchedule(
    val date: String,
    val predicted: Boolean = false,
    val lessons: List<StudentLesson> = emptyList()
)

@Serializable
data class StudentScheduleResponse(
    val group: String,
    @SerialName("start_date") val startDate: String,
    val days: Int,
    val schedule: List<StudentDaySchedule> = emptyList()
)

@Serializable
data class TeacherSearchResponse(
    val query: String? = null,
    val results: List<String> = emptyList(),
    val count: Int = 0
)

@Serializable
data class GroupSearchResponse(
    val query: String? = null,
    val results: List<String> = emptyList(),
    val count: Int = 0
)
