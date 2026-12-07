package com.studyplace.api.submodules.sessions.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.submodules.sessions.schemas.CreateStudySessionRequest
import com.studyplace.api.submodules.sessions.schemas.StudySessionDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseStudySessionRepository(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : StudySessionRepository {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun listRecent(auth: AuthenticatedContext, limit: Int): List<StudySessionDto> {
        val response = httpClient.get("${config.restBaseUrl}/study_sessions") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("select", "id,subject_id,duration_minutes,notes,studied_at")
            parameter("order", "studied_at.desc,id.desc")
            parameter("limit", limit.coerceIn(1, 500))
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel carregar o historico de sessoes de foco.")
        }
        return json.decodeFromString<List<StudySessionRow>>(response.bodyAsText()).map { it.toDto() }
    }

    override suspend fun create(auth: AuthenticatedContext, request: CreateStudySessionRequest): StudySessionDto {
        val payload = buildJsonObject {
            put("profile_id", auth.profileId)
            if (request.subjectId != null) {
                put("subject_id", request.subjectId)
            } else {
                put("subject_id", JsonNull)
            }
            put("duration_minutes", request.durationMinutes)
            val cleanNotes = request.notes?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanNotes != null) {
                put("notes", cleanNotes)
            } else {
                put("notes", JsonNull)
            }
        }

        val response = httpClient.post("${config.restBaseUrl}/study_sessions") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            val detail = response.bodyAsText().take(200)
            throw UpstreamServiceException("Nao foi possivel salvar a sessao de foco (${response.status.value}): $detail")
        }
        return json.decodeFromString<List<StudySessionRow>>(response.bodyAsText()).first().toDto()
    }
}

@Serializable
private data class StudySessionRow(
    val id: Long,
    @SerialName("subject_id") val subjectId: Long? = null,
    @SerialName("duration_minutes") val durationMinutes: Int,
    val notes: String? = null,
    @SerialName("studied_at") val studiedAt: String? = null,
) {
    fun toDto() = StudySessionDto(
        id = id,
        subjectId = subjectId,
        durationMinutes = durationMinutes,
        notes = notes,
        studiedAt = studiedAt,
    )
}
