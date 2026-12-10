package com.studyplace.api.submodules.attachments.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.submodules.attachments.schemas.AttachmentDto
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

class SupabaseAttachmentRepository(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : AttachmentRepository {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun listBySubject(auth: AuthenticatedContext, subjectId: Long): List<AttachmentDto> {
        val response = httpClient.get("${config.restBaseUrl}/study_attachments") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("subject_id", "eq.$subjectId")
            parameter(
                "select",
                "id,subject_id,chapter_id,lesson_id,media_type,file_name,mime_type,size_bytes,duration_seconds,storage_bucket,storage_path,created_at",
            )
            parameter("order", "created_at.desc")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel listar os anexos da materia.")
        }
        val rows = json.decodeFromString<List<AttachmentRow>>(response.bodyAsText())
        return attachSignedUrlsBatch(auth, rows)
    }

    override suspend fun listByLesson(auth: AuthenticatedContext, lessonId: Long): List<AttachmentDto> {
        val response = httpClient.get("${config.restBaseUrl}/study_attachments") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("lesson_id", "eq.$lessonId")
            parameter(
                "select",
                "id,subject_id,chapter_id,lesson_id,media_type,file_name,mime_type,size_bytes,duration_seconds,storage_bucket,storage_path,created_at",
            )
            parameter("order", "created_at.asc")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel listar os anexos da aula.")
        }
        val rows = json.decodeFromString<List<AttachmentRow>>(response.bodyAsText())
        return attachSignedUrlsBatch(auth, rows)
    }

    override suspend fun listByIds(auth: AuthenticatedContext, ids: Set<Long>): List<AttachmentDto> {
        if (ids.isEmpty()) return emptyList()
        val idFilter = ids.joinToString(",", prefix = "in.(", postfix = ")")
        val response = httpClient.get("${config.restBaseUrl}/study_attachments") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("id", idFilter)
            parameter(
                "select",
                "id,subject_id,chapter_id,lesson_id,media_type,file_name,mime_type,size_bytes,duration_seconds,storage_bucket,storage_path,created_at",
            )
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel consultar os anexos da aula.")
        }
        val rows = json.decodeFromString<List<AttachmentRow>>(response.bodyAsText())
        return attachSignedUrlsBatch(auth, rows)
    }

    override suspend fun findById(auth: AuthenticatedContext, attachmentId: Long): AttachmentDto? {
        val row = findRowById(auth, attachmentId) ?: return null
        return row.toDto(signedUrl = signPathOrNull(auth, row.storageBucket, row.storagePath))
    }

    override suspend fun upload(auth: AuthenticatedContext, command: AttachmentUploadCommand): AttachmentDto {
        val safeName = sanitizeFileName(command.fileName)
        val storagePath = "${auth.authUserId}/${command.subjectId}/${UUID.randomUUID()}_$safeName"

        val uploadResponse = httpClient.post("${config.storageBaseUrl}/object/$BUCKET_NAME/$storagePath") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("x-upsert", "true")
            header(HttpHeaders.ContentType, command.mimeType)
            setBody(command.bytes)
        }
        if (!uploadResponse.status.isSuccess()) {
            throw UpstreamServiceException(
                "Nao foi possivel enviar o arquivo para o Supabase Storage. Verifique se a migration 003 foi executada.",
            )
        }

        val payload = buildJsonObject {
            put("profile_id", auth.profileId)
            put("subject_id", command.subjectId)
            command.chapterId?.let { put("chapter_id", it) }
            command.lessonId?.let { put("lesson_id", it) }
            put("media_type", command.mediaType)
            put("file_name", command.fileName.trim())
            put("mime_type", command.mimeType)
            put("size_bytes", command.bytes.size.toLong())
            command.durationSeconds?.let { put("duration_seconds", it) }
            put("storage_bucket", BUCKET_NAME)
            put("storage_path", storagePath)
        }

        val insertResponse = httpClient.post("${config.restBaseUrl}/study_attachments") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        if (!insertResponse.status.isSuccess()) {
            // Tenta limpar objeto orfao no Storage em caso de falha na insercao
            runCatching { deleteObject(auth, BUCKET_NAME, storagePath) }
            throw UpstreamServiceException("Nao foi possivel registrar o anexo no banco de dados.")
        }

        val row = json.decodeFromString<List<AttachmentRow>>(insertResponse.bodyAsText()).first()
        return row.toDto(signedUrl = signPathOrNull(auth, row.storageBucket, row.storagePath))
    }

    override suspend fun createSignedUrl(
        auth: AuthenticatedContext,
        attachmentId: Long,
        expiresInSeconds: Int,
    ): String? {
        val row = findRowById(auth, attachmentId) ?: return null
        return signPathOrNull(auth, row.storageBucket, row.storagePath, expiresInSeconds)
    }

    override suspend fun delete(auth: AuthenticatedContext, attachmentId: Long): Boolean {
        val existing = findRowById(auth, attachmentId) ?: return false

        val response = httpClient.delete("${config.restBaseUrl}/study_attachments") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            header("Prefer", "return=representation")
            parameter("id", "eq.$attachmentId")
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel remover o anexo.")
        }

        runCatching { deleteObject(auth, existing.storageBucket, existing.storagePath) }
        return true
    }

    private suspend fun findRowById(auth: AuthenticatedContext, attachmentId: Long): AttachmentRow? {
        val response = httpClient.get("${config.restBaseUrl}/study_attachments") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            parameter("id", "eq.$attachmentId")
            parameter(
                "select",
                "id,subject_id,chapter_id,lesson_id,media_type,file_name,mime_type,size_bytes,duration_seconds,storage_bucket,storage_path,created_at",
            )
        }
        if (!response.status.isSuccess()) {
            throw UpstreamServiceException("Nao foi possivel consultar o anexo.")
        }
        return json.decodeFromString<List<AttachmentRow>>(response.bodyAsText()).firstOrNull()
    }

    /**
     * Assina múltiplos objetos do Supabase Storage em 1 única requisição em lote por bucket
     * (elimina o gargalo N+1 sequencial mantendo o mesmo JWT do usuário e as políticas RLS).
     */
    private suspend fun attachSignedUrlsBatch(
        auth: AuthenticatedContext,
        rows: List<AttachmentRow>,
        expiresInSeconds: Int = 3600,
    ): List<AttachmentDto> {
        if (rows.isEmpty()) return emptyList()
        if (rows.size == 1) {
            val single = rows.first()
            return listOf(single.toDto(signedUrl = signPathOrNull(auth, single.storageBucket, single.storagePath, expiresInSeconds)))
        }

        val signedByBucketAndPath = coroutineScope {
            rows.groupBy { it.storageBucket }.map { (bucket, bucketRows) ->
                async {
                    val paths = bucketRows.map { it.storagePath }.distinct()
                    val batchMap = signPathsBatchOrNull(auth, bucket, paths, expiresInSeconds)
                    if (batchMap != null) {
                        bucket to batchMap
                    } else {
                        // Fallback paralelo caso a API batch não retorne 200
                        val parallelMap = paths.map { path ->
                            async { path to signPathOrNull(auth, bucket, path, expiresInSeconds) }
                        }.awaitAll().mapNotNull { (path, url) -> url?.let { path to it } }.toMap()
                        bucket to parallelMap
                    }
                }
            }.awaitAll().toMap()
        }

        return rows.map { row ->
            val url = signedByBucketAndPath[row.storageBucket]?.get(row.storagePath)
            row.toDto(signedUrl = url)
        }
    }

    private suspend fun signPathsBatchOrNull(
        auth: AuthenticatedContext,
        bucket: String,
        paths: List<String>,
        expiresInSeconds: Int = 3600,
    ): Map<String, String>? = runCatching {
        val response = httpClient.post("${config.storageBaseUrl}/object/sign/$bucket") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
            contentType(ContentType.Application.Json)
            setBody(
                buildJsonObject {
                    put("expiresIn", expiresInSeconds)
                    put(
                        "paths",
                        buildJsonArray {
                            paths.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
                        },
                    )
                },
            )
        }
        if (!response.status.isSuccess()) return@runCatching null
        val signedItems = json.decodeFromString<List<BatchSignUrlItem>>(response.bodyAsText())
        buildMap<String, String> {
            signedItems.forEach { item ->
                val path = item.path ?: return@forEach
                val relative = item.signedUrl ?: return@forEach
                put(path, normalizeSignedUrl(relative))
            }
        }
    }.getOrNull()

    private fun normalizeSignedUrl(relative: String): String = when {
        relative.startsWith("http://") || relative.startsWith("https://") -> relative
        relative.startsWith("/storage/v1/") -> "${config.url}$relative"
        relative.startsWith("/") -> "${config.storageBaseUrl}$relative"
        else -> "${config.storageBaseUrl}/$relative"
    }

    private suspend fun signPathOrNull(
        auth: AuthenticatedContext,
        bucket: String,
        storagePath: String,
        expiresInSeconds: Int = 3600,
    ): String? {
        return runCatching {
            val response = httpClient.post("${config.storageBaseUrl}/object/sign/$bucket/$storagePath") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("expiresIn", expiresInSeconds) })
            }
            if (!response.status.isSuccess()) return@runCatching null

            val parsed = json.decodeFromString(SignUrlResponse.serializer(), response.bodyAsText())
            val relative = parsed.signedUrl ?: return@runCatching null
            normalizeSignedUrl(relative)
        }.getOrNull()
    }

    private suspend fun deleteObject(auth: AuthenticatedContext, bucket: String, storagePath: String) {
        httpClient.delete("${config.storageBaseUrl}/object/$bucket/$storagePath") {
            header("apikey", config.anonKey)
            header(HttpHeaders.Authorization, "Bearer ${auth.accessToken}")
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        return cleaned.takeLast(80).ifBlank { "arquivo" }
    }

    private companion object {
        const val BUCKET_NAME = "study-attachments"
    }
}

@Serializable
private data class AttachmentRow(
    val id: Long,
    @SerialName("subject_id") val subjectId: Long,
    @SerialName("chapter_id") val chapterId: Long? = null,
    @SerialName("lesson_id") val lessonId: Long? = null,
    @SerialName("media_type") val mediaType: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    @SerialName("duration_seconds") val durationSeconds: Int? = null,
    @SerialName("storage_bucket") val storageBucket: String = "study-attachments",
    @SerialName("storage_path") val storagePath: String,
    @SerialName("created_at") val createdAt: String? = null,
) {
    fun toDto(signedUrl: String?) = AttachmentDto(
        id = id,
        subjectId = subjectId,
        chapterId = chapterId,
        lessonId = lessonId,
        mediaType = mediaType,
        fileName = fileName,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        durationSeconds = durationSeconds,
        signedUrl = signedUrl,
        createdAt = createdAt,
    )
}

@Serializable
private data class SignUrlResponse(
    @SerialName("signedURL") val signedUrl: String? = null,
)

@Serializable
private data class BatchSignUrlItem(
    val path: String? = null,
    @SerialName("signedURL") val signedUrl: String? = null,
    val error: String? = null,
)
