package com.studyplace.api.submodules.chapters.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.submodules.chapters.schemas.ChapterDto
import com.studyplace.api.submodules.chapters.schemas.CreateChapterRequest
import com.studyplace.api.submodules.chapters.schemas.UpdateChapterRequest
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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseChapterRepository(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : ChapterRepository {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun listBySubject(auth: AuthenticatedContext, subjectId: Long): List<ChapterDto> {
        val response = httpClient.get("${config.restBaseUrl}/study_chapters") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("subject_id", "eq.$subjectId")
            parameter("select", "id,subject_id,title,description,position,created_at,updated_at")
            parameter("order", "position.asc,id.asc")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel listar os capitulos.")
        }
        return json.decodeFromString<List<ChapterRow>>(response.bodyAsText()).map { it.toDto() }
    }

    override suspend fun findById(auth: AuthenticatedContext, chapterId: Long): ChapterDto? {
        val response = httpClient.get("${config.restBaseUrl}/study_chapters") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("id", "eq.$chapterId")
            parameter("select", "id,subject_id,title,description,position,created_at,updated_at")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel buscar o capitulo.")
        }
        return json.decodeFromString<List<ChapterRow>>(response.bodyAsText()).firstOrNull()?.toDto()
    }

    override suspend fun create(auth: AuthenticatedContext, request: CreateChapterRequest): ChapterDto {
        val payload = buildJsonObject {
            put("profile_id", auth.profileId)
            put("subject_id", request.subjectId)
            put("title", request.title.trim())
            request.description?.trim()?.takeIf { it.isNotEmpty() }?.let { put("description", it) }
            request.position?.let { put("position", it) }
        }

        val response = httpClient.post("${config.restBaseUrl}/study_chapters") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel criar o capitulo.")
        }
        return json.decodeFromString<List<ChapterRow>>(response.bodyAsText()).first().toDto()
    }

    override suspend fun update(
        auth: AuthenticatedContext,
        chapterId: Long,
        request: UpdateChapterRequest,
    ): ChapterDto? {
        val payload = buildJsonObject {
            request.title?.let { put("title", it.trim()) }
            request.description?.let { put("description", it.trim()) }
            request.position?.let { put("position", it) }
        }

        val response = httpClient.patch("${config.restBaseUrl}/study_chapters") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$chapterId")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel atualizar o capitulo.")
        }
        return json.decodeFromString<List<ChapterRow>>(response.bodyAsText()).firstOrNull()?.toDto()
    }

    override suspend fun delete(auth: AuthenticatedContext, chapterId: Long): Boolean {
        val response = httpClient.delete("${config.restBaseUrl}/study_chapters") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$chapterId")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel remover o capitulo.")
        }
        return json.decodeFromString<List<ChapterRow>>(response.bodyAsText()).isNotEmpty()
    }
}

@Serializable
private data class ChapterRow(
    val id: Long,
    @SerialName("subject_id") val subjectId: Long,
    val title: String,
    val description: String? = null,
    val position: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDto() = ChapterDto(
        id = id,
        subjectId = subjectId,
        title = title,
        description = description,
        position = position,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
