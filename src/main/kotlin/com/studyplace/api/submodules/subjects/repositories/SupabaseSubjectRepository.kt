package com.studyplace.api.submodules.subjects.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.submodules.subjects.schemas.CreateSubjectRequest
import com.studyplace.api.submodules.subjects.schemas.SubjectDto
import com.studyplace.api.submodules.subjects.schemas.UpdateSubjectRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseSubjectRepository(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : SubjectRepository {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun list(auth: AuthenticatedContext): List<SubjectDto> = coroutineScope {
        val subjectsDeferred = async {
            val response = httpClient.get("${config.restBaseUrl}/study_subjects") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
                parameter("select", "id,title,description,color_hex,icon,position,created_at,updated_at")
                parameter("order", "position.asc,id.asc")
            }
            if (!response.status.isSuccess()) {
                throw UpstreamServiceException("Nao foi possivel listar as materias.")
            }
            json.decodeFromString<List<SubjectRow>>(response.bodyAsText())
        }
        val chaptersDeferred = async { fetchSubjectIdCounts(auth, "study_chapters") }
        val lessonStatsDeferred = async { fetchLessonStatsBySubject(auth) }
        val attachmentsDeferred = async { fetchSubjectIdCounts(auth, "study_attachments") }
        val studyMinutesDeferred = async { fetchStudyMinutesBySubject(auth) }

        val subjects = subjectsDeferred.await()
        if (subjects.isEmpty()) {
            chaptersDeferred.cancel()
            lessonStatsDeferred.cancel()
            attachmentsDeferred.cancel()
            studyMinutesDeferred.cancel()
            return@coroutineScope emptyList()
        }

        val chaptersBySubject = chaptersDeferred.await()
        val lessonStatsBySubject = lessonStatsDeferred.await()
        val attachmentsBySubject = attachmentsDeferred.await()
        val studyMinutesBySubject = studyMinutesDeferred.await()

        subjects.map { row ->
            val lessonStats = lessonStatsBySubject[row.id]
            row.toDto().copy(
                chaptersCount = chaptersBySubject[row.id] ?: 0,
                lessonsCount = lessonStats?.first ?: 0,
                hasFavorite = lessonStats?.second ?: false,
                attachmentsCount = attachmentsBySubject[row.id] ?: 0,
                studyMinutes = studyMinutesBySubject[row.id] ?: 0,
            )
        }
    }

    private suspend fun fetchSubjectIdCounts(auth: AuthenticatedContext, table: String): Map<Long, Int> =
        runCatching {
            val res = httpClient.get("${config.restBaseUrl}/$table") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
                parameter("select", "subject_id")
            }
            if (!res.status.isSuccess()) return@runCatching emptyMap()
            json.decodeFromString<List<SubjectRefRow>>(res.bodyAsText())
                .mapNotNull { it.subjectId }
                .groupingBy { it }
                .eachCount()
        }.getOrDefault(emptyMap())

    private suspend fun fetchLessonStatsBySubject(auth: AuthenticatedContext): Map<Long, Pair<Int, Boolean>> =
        runCatching {
            val res = httpClient.get("${config.restBaseUrl}/study_lessons") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
                parameter("select", "subject_id,is_favorite")
            }
            if (!res.status.isSuccess()) return@runCatching emptyMap()
            json.decodeFromString<List<LessonStatRow>>(res.bodyAsText())
                .groupBy { it.subjectId }
                .mapValues { (_, list) -> list.size to list.any { it.isFavorite } }
        }.getOrDefault(emptyMap())

    private suspend fun fetchStudyMinutesBySubject(auth: AuthenticatedContext): Map<Long, Int> =
        runCatching {
            val res = httpClient.get("${config.restBaseUrl}/study_sessions") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
                parameter("select", "subject_id,duration_minutes")
            }
            if (!res.status.isSuccess()) return@runCatching emptyMap()
            json.decodeFromString<List<SessionStatRow>>(res.bodyAsText())
                .filter { it.subjectId != null }
                .groupBy { it.subjectId!! }
                .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
        }.getOrDefault(emptyMap())

    override suspend fun findById(auth: AuthenticatedContext, subjectId: Long): SubjectDto? {
        val response = httpClient.get("${config.restBaseUrl}/study_subjects") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("id", "eq.$subjectId")
            parameter("select", "id,title,description,color_hex,icon,position,created_at,updated_at")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel buscar a materia.")
        }
        return json.decodeFromString<List<SubjectRow>>(response.bodyAsText()).firstOrNull()?.toDto()
    }

    override suspend fun create(auth: AuthenticatedContext, request: CreateSubjectRequest): SubjectDto {
        val payload = buildJsonObject {
            put("profile_id", auth.profileId)
            put("title", request.title.trim())
            request.description?.trim()?.takeIf { it.isNotEmpty() }?.let { put("description", it) }
            put("color_hex", request.colorHex)
            put("icon", request.icon)
        }

        val response = httpClient.post("${config.restBaseUrl}/study_subjects") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel criar a materia.")
        }
        return json.decodeFromString<List<SubjectRow>>(response.bodyAsText()).first().toDto()
    }

    override suspend fun update(
        auth: AuthenticatedContext,
        subjectId: Long,
        request: UpdateSubjectRequest,
    ): SubjectDto? {
        val payload = buildJsonObject {
            request.title?.let { put("title", it.trim()) }
            request.description?.let { put("description", it.trim()) }
            request.colorHex?.let { put("color_hex", it) }
            request.icon?.let { put("icon", it) }
            request.position?.let { put("position", it) }
        }

        val response = httpClient.patch("${config.restBaseUrl}/study_subjects") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$subjectId")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel atualizar a materia.")
        }
        return json.decodeFromString<List<SubjectRow>>(response.bodyAsText()).firstOrNull()?.toDto()
    }

    override suspend fun delete(auth: AuthenticatedContext, subjectId: Long): Boolean {
        val response = httpClient.delete("${config.restBaseUrl}/study_subjects") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$subjectId")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel remover a materia.")
        }
        return json.decodeFromString<List<SubjectRow>>(response.bodyAsText()).isNotEmpty()
    }
}

@Serializable
private data class SubjectRefRow(
    @SerialName("subject_id") val subjectId: Long? = null,
)

@Serializable
private data class LessonStatRow(
    @SerialName("subject_id") val subjectId: Long,
    @SerialName("is_favorite") val isFavorite: Boolean = false,
)

@Serializable
private data class SessionStatRow(
    @SerialName("subject_id") val subjectId: Long? = null,
    @SerialName("duration_minutes") val durationMinutes: Int = 0,
)

@Serializable
private data class SubjectRow(
    val id: Long,
    val title: String,
    val description: String? = null,
    @SerialName("color_hex") val colorHex: String = "#013758",
    val icon: String = "book",
    val position: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDto() = SubjectDto(
        id = id,
        title = title,
        description = description,
        colorHex = colorHex,
        icon = icon,
        position = position,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
