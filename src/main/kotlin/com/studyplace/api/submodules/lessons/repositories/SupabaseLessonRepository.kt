package com.studyplace.api.submodules.lessons.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.submodules.lessons.schemas.CreateLessonRequest
import com.studyplace.api.submodules.lessons.schemas.LessonBlockDto
import com.studyplace.api.submodules.lessons.schemas.LessonBlockInput
import com.studyplace.api.submodules.lessons.schemas.LessonSummaryDto
import com.studyplace.api.submodules.lessons.schemas.UpdateLessonRequest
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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseLessonRepository(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : LessonRepository {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun listBySubject(auth: AuthenticatedContext, subjectId: Long): List<LessonSummaryDto> {
        val response = httpClient.get("${config.restBaseUrl}/study_lessons") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("subject_id", "eq.$subjectId")
            parameter("select", "id,subject_id,chapter_id,title,position,is_favorite,created_at,updated_at")
            parameter("order", "position.asc,id.asc")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel listar as aulas.")
        }
        return json.decodeFromString<List<LessonRow>>(response.bodyAsText()).map { it.toDto() }
    }

    override suspend fun findById(auth: AuthenticatedContext, lessonId: Long): LessonSummaryDto? {
        val response = httpClient.get("${config.restBaseUrl}/study_lessons") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("id", "eq.$lessonId")
            parameter("select", "id,subject_id,chapter_id,title,position,is_favorite,created_at,updated_at")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel consultar a aula.")
        }
        return json.decodeFromString<List<LessonRow>>(response.bodyAsText()).firstOrNull()?.toDto()
    }

    override suspend fun create(auth: AuthenticatedContext, request: CreateLessonRequest): LessonSummaryDto {
        val payload = buildJsonObject {
            put("profile_id", auth.profileId)
            put("subject_id", request.subjectId)
            request.chapterId?.let { put("chapter_id", it) }
            put("title", request.title.trim())
            request.position?.let { put("position", it) }
        }

        val response = httpClient.post("${config.restBaseUrl}/study_lessons") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel criar a aula.")
        }
        return json.decodeFromString<List<LessonRow>>(response.bodyAsText()).first().toDto()
    }

    override suspend fun update(
        auth: AuthenticatedContext,
        lessonId: Long,
        request: UpdateLessonRequest,
    ): LessonSummaryDto? {
        val payload = buildJsonObject {
            request.title?.let { put("title", it.trim()) }
            if (request.moveToRoot) {
                put("chapter_id", JsonNull)
            } else {
                request.chapterId?.let { put("chapter_id", it) }
            }
            request.position?.let { put("position", it) }
            request.isFavorite?.let { put("is_favorite", it) }
        }

        val response = httpClient.patch("${config.restBaseUrl}/study_lessons") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$lessonId")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel atualizar a aula.")
        }
        return json.decodeFromString<List<LessonRow>>(response.bodyAsText()).firstOrNull()?.toDto()
    }

    override suspend fun delete(auth: AuthenticatedContext, lessonId: Long): Boolean {
        val response = httpClient.delete("${config.restBaseUrl}/study_lessons") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$lessonId")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel remover a aula.")
        }
        return json.decodeFromString<List<LessonRow>>(response.bodyAsText()).isNotEmpty()
    }

    override suspend fun listBlocks(auth: AuthenticatedContext, lessonId: Long): List<LessonBlockDto> {
        val response = httpClient.get("${config.restBaseUrl}/lesson_blocks") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("lesson_id", "eq.$lessonId")
            parameter("select", "id,lesson_id,block_type,position,text_content,is_checked,attachment_id")
            parameter("order", "position.asc,id.asc")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel carregar os blocos da aula.")
        }
        return json.decodeFromString<List<LessonBlockRow>>(response.bodyAsText()).map { it.toDto() }
    }

    override suspend fun replaceBlocks(
        auth: AuthenticatedContext,
        lessonId: Long,
        blocks: List<LessonBlockInput>,
    ): List<LessonBlockDto> {
        val deleteResponse = httpClient.delete("${config.restBaseUrl}/lesson_blocks") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("lesson_id", "eq.$lessonId")
        }
        if (!deleteResponse.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel atualizar os blocos da aula.")
        }

        if (blocks.isEmpty()) return emptyList()

        val payload = buildJsonArray {
            blocks.forEachIndexed { index, block ->
                add(
                    buildJsonObject {
                        put("profile_id", auth.profileId)
                        put("lesson_id", lessonId)
                        put("block_type", block.blockType)
                        put("position", index)
                        put("text_content", block.textContent)
                        put("is_checked", block.isChecked)
                        if (block.attachmentId != null) {
                            put("attachment_id", block.attachmentId)
                        } else {
                            put("attachment_id", JsonNull)
                        }
                    },
                )
            }
        }

        val insertResponse = httpClient.post("${config.restBaseUrl}/lesson_blocks") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!insertResponse.status.isSuccess()) {
            val detail = insertResponse.bodyAsText().take(240)
            throw UpstreamServiceException("Nao foi possivel salvar os blocos da aula (${insertResponse.status.value}): $detail")
        }

        return json.decodeFromString<List<LessonBlockRow>>(insertResponse.bodyAsText()).map { it.toDto() }
    }
}

@Serializable
private data class LessonRow(
    val id: Long,
    @SerialName("subject_id") val subjectId: Long,
    @SerialName("chapter_id") val chapterId: Long? = null,
    val title: String,
    val position: Int = 0,
    @SerialName("is_favorite") val isFavorite: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDto() = LessonSummaryDto(
        id = id,
        subjectId = subjectId,
        chapterId = chapterId,
        title = title,
        position = position,
        isFavorite = isFavorite,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

@Serializable
private data class LessonBlockRow(
    val id: Long,
    @SerialName("lesson_id") val lessonId: Long,
    @SerialName("block_type") val blockType: String,
    val position: Int = 0,
    @SerialName("text_content") val textContent: String = "",
    @SerialName("is_checked") val isChecked: Boolean = false,
    @SerialName("attachment_id") val attachmentId: Long? = null,
) {
    fun toDto() = LessonBlockDto(
        id = id,
        lessonId = lessonId,
        blockType = blockType,
        position = position,
        textContent = textContent,
        isChecked = isChecked,
        attachmentId = attachmentId,
    )
}
