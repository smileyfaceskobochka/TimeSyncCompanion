package com.m3.widget.glance.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.encodeURLPathPart
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object TimeSyncBotApiClient {

    // Default to production TimeSyncBot public endpoint
    const val DEFAULT_BASE_URL = "https://katze-fra2.meowww.me/api/v1"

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
    suspend fun searchTeachers(query: String, baseUrl: String = DEFAULT_BASE_URL): List<String> {
        val url = "$baseUrl/teachers/search"
        val response = httpClient.get(url) {
            parameter("q", query)
        }.body<TeacherSearchResponse>()
        return response.results
    }

    /**
     * Search student groups by substring.
     */
    suspend fun searchGroups(query: String, baseUrl: String = DEFAULT_BASE_URL): List<String> {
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
        baseUrl: String = DEFAULT_BASE_URL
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
        baseUrl: String = DEFAULT_BASE_URL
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
        baseUrl: String = DEFAULT_BASE_URL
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
}
