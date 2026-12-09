package com.studyplace.api.submodules.library.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.submodules.library.schemas.LibraryPageAnnotationDto
import com.studyplace.api.submodules.library.schemas.UpsertLibraryPageAnnotationRequest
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseLibraryAnnotationRepository(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : LibraryAnnotationRepository {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun listByBook(
        auth: AuthenticatedContext,
        bookId: String,
    ): List<LibraryPageAnnotationDto> {
        val response = httpClient.get("${config.restBaseUrl}/library_page_annotations") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("book_id", "eq.$bookId")
            parameter("select", "book_id,page_index,strokes_json,updated_at")
            parameter("order", "page_index.asc")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException(
                "Nao foi possivel carregar as anotacoes do livro. Verifique se a migration 006 foi executada.",
            )
        }
        val rows = json.decodeFromString<List<LibraryAnnotationRow>>(response.bodyAsText())
        return rows.map { it.toDto() }
    }

    override suspend fun upsertPage(
        auth: AuthenticatedContext,
        request: UpsertLibraryPageAnnotationRequest,
    ): LibraryPageAnnotationDto {
        val payload = buildJsonObject {
            put("profile_id", auth.profileId)
            put("book_id", request.bookId)
            put("page_index", request.pageIndex)
            put("strokes_json", request.strokesJson)
        }

        val response = httpClient.post("${config.restBaseUrl}/library_page_annotations") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "resolution=merge-duplicates,return=representation")
            parameter("on_conflict", "profile_id,book_id,page_index")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel salvar as anotacoes da pagina do PDF.")
        }
        val row = json.decodeFromString<List<LibraryAnnotationRow>>(response.bodyAsText()).firstOrNull()
        return row?.toDto() ?: LibraryPageAnnotationDto(
            bookId = request.bookId,
            pageIndex = request.pageIndex,
            strokesJson = request.strokesJson,
        )
    }
}

@Serializable
private data class LibraryAnnotationRow(
    @SerialName("book_id") val bookId: String,
    @SerialName("page_index") val pageIndex: Int,
    @SerialName("strokes_json") val strokesJson: String = "[]",
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDto() = LibraryPageAnnotationDto(
        bookId = bookId,
        pageIndex = pageIndex,
        strokesJson = strokesJson,
        updatedAt = updatedAt,
    )
}
