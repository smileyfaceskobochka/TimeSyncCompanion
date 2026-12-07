package com.smileyfaceskobochka.timesynccompanion.data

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
    val date: String? = null,
    @SerialName("pair_number") val pairNumber: Int? = null,
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    val subject: String = "",
    @SerialName("class_type") val classType: String? = null,
    val building: String? = null,
    val room: String? = null,
    @SerialName("group_name") val groupName: String? = null,
    val subgroup: Int? = null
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
    @SerialName("start_date") val startDate: String = "",
    val days: Int = 1,
    val schedule: List<TeacherDaySchedule> = emptyList()
)

@Serializable
data class StudentLesson(
    @SerialName("pair_number") val pairNumber: Int? = null,
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    val subject: String = "",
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

@Serializable
data class SubgroupDetail(
    val subgroup: String? = null,
    val teacher: String? = null,
    val location: String? = null,
    val classType: String? = null,
    val subject: String? = null
)

@Serializable
data class GroupedLessonItem(
    val id: String,
    val pairNumber: Int?,
    val time: String,
    val subject: String,
    val classType: String?,
    val location: String?,
    val secondaryInfo: String? = null,
    val count: Int,
    val details: List<SubgroupDetail> = emptyList()
)

@Serializable
data class BuildingsResponse(
    val buildings: List<String> = emptyList(),
    val count: Int = 0
)

@Serializable
data class AvailablePairsResponse(
    val building: String,
    val date: String,
    @SerialName("available_pairs") val availablePairs: List<Int> = emptyList()
)

@Serializable
data class FreeRoomsResponse(
    val building: String,
    val date: String,
    @SerialName("pair_number") val pairNumber: Int,
    val time: String? = null,
    @SerialName("free_rooms") val freeRooms: List<String> = emptyList(),
    val count: Int = 0
)

@Serializable
data class FreeSlotDTO(
    @SerialName("pair_number") val pairNumber: Int,
    val time: String
)

@Serializable
data class CommonFreeSlotsResponse(
    val date: String,
    val groups: List<String> = emptyList(),
    @SerialName("occupied_pairs") val occupiedPairs: List<Int> = emptyList(),
    @SerialName("free_pairs") val freePairs: List<FreeSlotDTO> = emptyList(),
    @SerialName("has_common_slots") val hasCommonSlots: Boolean = false
)

@Serializable
data class HealthResponse(
    val status: String = "ok",
    val timestamp: String = "",
    @SerialName("database_connected") val databaseConnected: Boolean = true,
    @SerialName("tracked_groups_count") val trackedGroupsCount: Int = 0,
    @SerialName("teachers_mapped") val teachersMapped: Boolean = true,
    @SerialName("teachers_count") val teachersCount: Int = 0
)

@Serializable
data class FavoriteItem(
    val id: Long = 0,
    val type: String, // "STUDENT" or "TEACHER"
    val name: String,
    val addedAt: Long = 0
)
