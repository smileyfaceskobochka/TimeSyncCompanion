package com.smileyfaceskobochka.timesynccompanion.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object TimeSyncBotApiClient {

    // Default to production TimeSyncBot public endpoint
    const val DEFAULT_BASE_URL = "https://katze-fra2.meowww.me/api/v1"

    @Volatile
    private var configuredBaseUrl: String = DEFAULT_BASE_URL

    fun getBaseUrl(): String = configuredBaseUrl

    fun setBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        configuredBaseUrl = if (clean.isNotBlank()) clean else DEFAULT_BASE_URL
    }

    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val httpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(jsonConfig)
        }
    }

    /**
     * Search teachers by substring.
     */
    suspend fun searchTeachers(query: String, baseUrl: String = getBaseUrl()): List<String> {
        val url = "$baseUrl/teachers/search"
        val response = httpClient.get(url) {
            parameter("q", query)
        }.body<TeacherSearchResponse>()
        return response.results
    }

    /**
     * Search student groups by substring.
     */
    suspend fun searchGroups(query: String, baseUrl: String = getBaseUrl()): List<String> {
        val url = "$baseUrl/groups/search"
        val response = httpClient.get(url) {
            parameter("q", query)
        }.body<GroupSearchResponse>()
        return response.results
    }

    /**
     * Get official curriculum/study plan records for a teacher.
     */
    suspend fun getTeacherCurriculum(
        teacherName: String,
        baseUrl: String = getBaseUrl()
    ): TeacherCurriculumResponse {
        val encodedName = URLEncoder.encode(teacherName, StandardCharsets.UTF_8.toString()).replace("+", "%20")
        val url = "$baseUrl/teachers/$encodedName/curriculum"
        return httpClient.get(url).body<TeacherCurriculumResponse>()
    }

    /**
     * Get scheduled lessons for a teacher starting from date for N days.
     */
    suspend fun getTeacherSchedule(
        teacherName: String,
        days: Int = 1,
        date: String? = null,
        baseUrl: String = getBaseUrl()
    ): TeacherScheduleResponse {
        val encodedName = URLEncoder.encode(teacherName, StandardCharsets.UTF_8.toString()).replace("+", "%20")
        val url = "$baseUrl/teachers/$encodedName/schedule"
        return httpClient.get(url) {
            parameter("days", days)
            if (!date.isNullOrBlank()) {
                parameter("date", date)
            }
        }.body<TeacherScheduleResponse>()
    }

    /**
     * Get group schedule starting from date for N days.
     */
    suspend fun getGroupSchedule(
        groupName: String,
        days: Int = 1,
        date: String? = null,
        baseUrl: String = getBaseUrl()
    ): StudentScheduleResponse {
        val encodedGroup = URLEncoder.encode(groupName, StandardCharsets.UTF_8.toString()).replace("+", "%20")
        val url = "$baseUrl/schedule/$encodedGroup"
        return httpClient.get(url) {
            parameter("days", days)
            if (!date.isNullOrBlank()) {
                parameter("date", date)
            }
        }.body<StudentScheduleResponse>()
    }

    /**
     * Get list of university campus buildings.
     */
    suspend fun getBuildings(baseUrl: String = getBaseUrl()): List<String> {
        val url = "$baseUrl/occupancy/buildings"
        val response = httpClient.get(url).body<BuildingsResponse>()
        return response.buildings
    }

    /**
     * Get available pairs with schedule records for building and date.
     */
    suspend fun getAvailablePairs(
        building: String,
        date: String? = null,
        baseUrl: String = getBaseUrl()
    ): List<Int> {
        val url = "$baseUrl/occupancy/available-pairs"
        val response = httpClient.get(url) {
            parameter("building", building)
            if (!date.isNullOrBlank()) {
                parameter("date", date)
            }
        }.body<AvailablePairsResponse>()
        return response.availablePairs
    }

    /**
     * Find unoccupied rooms in building for given date and pair.
     */
    suspend fun getFreeRooms(
        building: String,
        pair: Int,
        date: String? = null,
        baseUrl: String = getBaseUrl()
    ): FreeRoomsResponse {
        val url = "$baseUrl/occupancy/free-rooms"
        return httpClient.get(url) {
            parameter("building", building)
            parameter("pair", pair)
            if (!date.isNullOrBlank()) {
                parameter("date", date)
            }
        }.body<FreeRoomsResponse>()
    }

    /**
     * Find mutual free windows/slots between multiple academic groups.
     */
    suspend fun getCommonFreeSlots(
        groups: List<String>,
        date: String? = null,
        baseUrl: String = getBaseUrl()
    ): CommonFreeSlotsResponse {
        val url = "$baseUrl/meetings/free-slots"
        val groupsParam = groups.joinToString(",")
        return httpClient.get(url) {
            parameter("groups", groupsParam)
            if (!date.isNullOrBlank()) {
                parameter("date", date)
            }
        }.body<CommonFreeSlotsResponse>()
    }

    /**
     * Check backend system and database health status.
     */
    suspend fun getHealth(baseUrl: String = getBaseUrl()): HealthResponse {
        val url = "$baseUrl/health"
        return httpClient.get(url).body<HealthResponse>()
    }
}
