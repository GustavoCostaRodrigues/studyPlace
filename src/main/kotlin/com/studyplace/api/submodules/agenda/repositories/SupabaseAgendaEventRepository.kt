package com.studyplace.api.submodules.agenda.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.submodules.agenda.schemas.AgendaEventDto
import com.studyplace.api.submodules.agenda.schemas.CreateAgendaEventRequest
import com.studyplace.api.submodules.agenda.schemas.UpdateAgendaEventRequest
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseAgendaEventRepository(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : AgendaEventRepository {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun list(auth: AuthenticatedContext): List<AgendaEventDto> {
        val response = httpClient.get("${config.restBaseUrl}/agenda_events") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter(
                "select",
                "id,subject_id,title,description,location,category,starts_at,ends_at,all_day,is_important,is_completed,reminder_minutes_before,created_at,updated_at",
            )
            parameter("order", "starts_at.asc,id.asc")
        }
        if (!response.status.isSuccess()) {
            val detail = response.bodyAsText().take(200)
            throw UpstreamServiceException("Nao foi possivel carregar a agenda (${response.status.value}): $detail")
        }
        return json.decodeFromString<List<AgendaEventRow>>(response.bodyAsText()).map { it.toDto() }
    }

    override suspend fun create(auth: AuthenticatedContext, request: CreateAgendaEventRequest): AgendaEventDto {
        val payload = buildJsonObject {
            put("profile_id", auth.profileId)
            if (request.subjectId != null) {
                put("subject_id", request.subjectId)
            } else {
                put("subject_id", JsonNull)
            }
            put("title", request.title.trim())
            val cleanDesc = request.description?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanDesc != null) put("description", cleanDesc) else put("description", JsonNull)
            val cleanLoc = request.location?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanLoc != null) put("location", cleanLoc) else put("location", JsonNull)
            put("category", request.category)
            put("starts_at", request.startsAt)
            val cleanEnds = request.endsAt?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanEnds != null) put("ends_at", cleanEnds) else put("ends_at", JsonNull)
            put("all_day", request.allDay)
            put("is_important", request.isImportant)
            put("is_completed", false)
            put(
                "reminder_minutes_before",
                JsonArray(request.reminderMinutesBefore.map { JsonPrimitive(it) }),
            )
        }

        val response = httpClient.post("${config.restBaseUrl}/agenda_events") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            val detail = response.bodyAsText().take(200)
            throw UpstreamServiceException("Nao foi possivel criar o compromisso (${response.status.value}): $detail")
        }
        return json.decodeFromString<List<AgendaEventRow>>(response.bodyAsText()).first().toDto()
    }

    override suspend fun update(
        auth: AuthenticatedContext,
        eventId: Long,
        request: UpdateAgendaEventRequest,
    ): AgendaEventDto? {
        val payload = buildJsonObject {
            request.title?.let { put("title", it.trim()) }
            if (request.description != null) {
                val clean = request.description.trim()
                if (clean.isEmpty()) put("description", JsonNull) else put("description", clean)
            }
            if (request.location != null) {
                val clean = request.location.trim()
                if (clean.isEmpty()) put("location", JsonNull) else put("location", clean)
            }
            request.category?.let { put("category", it) }
            when {
                request.clearSubjectId -> put("subject_id", JsonNull)
                request.subjectId != null -> put("subject_id", request.subjectId)
            }
            request.startsAt?.let { put("starts_at", it) }
            when {
                request.clearEndsAt -> put("ends_at", JsonNull)
                request.endsAt != null -> put("ends_at", request.endsAt)
            }
            request.allDay?.let { put("all_day", it) }
            request.isImportant?.let { put("is_important", it) }
            request.isCompleted?.let { put("is_completed", it) }
            request.reminderMinutesBefore?.let { reminders ->
                put("reminder_minutes_before", JsonArray(reminders.map { JsonPrimitive(it) }))
            }
        }

        val response = httpClient.patch("${config.restBaseUrl}/agenda_events") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$eventId")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            val detail = response.bodyAsText().take(200)
            throw UpstreamServiceException("Nao foi possivel atualizar o compromisso (${response.status.value}): $detail")
        }
        return json.decodeFromString<List<AgendaEventRow>>(response.bodyAsText()).firstOrNull()?.toDto()
    }

    override suspend fun delete(auth: AuthenticatedContext, eventId: Long): Boolean {
        val response = httpClient.delete("${config.restBaseUrl}/agenda_events") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$eventId")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel remover o compromisso.")
        }
        return json.decodeFromString<List<AgendaEventRow>>(response.bodyAsText()).isNotEmpty()
    }
}

@Serializable
private data class AgendaEventRow(
    val id: Long,
    @SerialName("subject_id") val subjectId: Long? = null,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val category: String = "OTHER",
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("all_day") val allDay: Boolean = false,
    @SerialName("is_important") val isImportant: Boolean = false,
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("reminder_minutes_before") val reminderMinutesBefore: List<Int> = listOf(30),
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDto() = AgendaEventDto(
        id = id,
        subjectId = subjectId,
        title = title,
        description = description,
        location = location,
        category = category,
        startsAt = startsAt,
        endsAt = endsAt,
        allDay = allDay,
        isImportant = isImportant,
        isCompleted = isCompleted,
        reminderMinutesBefore = reminderMinutesBefore,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
