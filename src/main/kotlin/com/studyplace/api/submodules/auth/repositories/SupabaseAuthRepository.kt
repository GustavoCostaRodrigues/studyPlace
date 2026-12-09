package com.studyplace.api.submodules.auth.repositories

import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.BadRequestException
import com.studyplace.api.core.errors.ConflictException
import com.studyplace.api.core.errors.UnauthorizedException
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.submodules.auth.schemas.AuthResponse
import com.studyplace.api.submodules.auth.schemas.AuthSessionDto
import com.studyplace.api.submodules.auth.schemas.UserProfileDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.UUID

class SupabaseAuthRepository(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : AuthRepository {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun register(name: String, email: String, password: String): AuthResponse {
        val response = executeSafely {
            httpClient.post("${config.authBaseUrl}/signup") {
                header("apikey", config.anonKey)
                contentType(ContentType.Application.Json)
                setBody(
                    SupabaseSignUpPayload(
                        email = email,
                        password = password,
                        data = SupabaseUserMetadataPayload(fullName = name),
                    ),
                )
            }
        }

        val bodyText = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw mapSupabaseError(response.status, bodyText)
        }

        val parsed = json.decodeFromString(SupabaseSignUpResponse.serializer(), bodyText)
        val userPayload = parsed.user ?: SupabaseUserPayload(
            id = parsed.id ?: throw UpstreamServiceException("Resposta inesperada do servico de autenticacao."),
            email = parsed.email ?: email,
            userMetadata = parsed.userMetadata,
            identities = parsed.identities,
        )

        // Quando a confirmacao de e-mail esta ativa no Supabase, cadastro duplicado retorna identities vazio
        if (userPayload.identities != null && userPayload.identities.isEmpty() && parsed.accessToken == null) {
            throw ConflictException(
                message = "Este e-mail ja esta cadastrado.",
                fieldErrors = mapOf("email" to "Este e-mail ja esta em uso."),
            )
        }

        val session = if (!parsed.accessToken.isNullOrBlank() && !parsed.refreshToken.isNullOrBlank()) {
            AuthSessionDto(
                accessToken = parsed.accessToken,
                refreshToken = parsed.refreshToken,
                tokenType = parsed.tokenType ?: "Bearer",
                expiresIn = parsed.expiresIn ?: 3600L,
            )
        } else {
            null
        }

        val profile = session?.let { fetchProfileOrNull(userPayload.id, it.accessToken) }
            ?: userPayload.toUserProfileDto(fallbackName = name, fallbackEmail = email)

        return AuthResponse(
            user = profile,
            session = session,
            requiresEmailConfirmation = session == null,
        )
    }

    override suspend fun login(email: String, password: String): AuthResponse {
        val response = executeSafely {
            httpClient.post("${config.authBaseUrl}/token") {
                parameter("grant_type", "password")
                header("apikey", config.anonKey)
                contentType(ContentType.Application.Json)
                setBody(SupabaseLoginPayload(email = email, password = password))
            }
        }

        val bodyText = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw mapSupabaseError(response.status, bodyText)
        }

        val parsed = json.decodeFromString(SupabaseSessionResponse.serializer(), bodyText)
        val session = AuthSessionDto(
            accessToken = parsed.accessToken,
            refreshToken = parsed.refreshToken,
            tokenType = parsed.tokenType ?: "Bearer",
            expiresIn = parsed.expiresIn ?: 3600L,
        )

        val profile = fetchProfileOrNull(parsed.user.id, session.accessToken)
            ?: parsed.user.toUserProfileDto(fallbackEmail = email)

        return AuthResponse(
            user = profile,
            session = session,
            requiresEmailConfirmation = false,
        )
    }

    override suspend fun refreshSession(refreshToken: String): AuthResponse {
        val response = executeSafely {
            httpClient.post("${config.authBaseUrl}/token") {
                parameter("grant_type", "refresh_token")
                header("apikey", config.anonKey)
                contentType(ContentType.Application.Json)
                setBody(SupabaseRefreshPayload(refreshToken = refreshToken))
            }
        }

        val bodyText = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw mapSupabaseError(response.status, bodyText)
        }

        val parsed = json.decodeFromString(SupabaseSessionResponse.serializer(), bodyText)
        val session = AuthSessionDto(
            accessToken = parsed.accessToken,
            refreshToken = parsed.refreshToken,
            tokenType = parsed.tokenType ?: "Bearer",
            expiresIn = parsed.expiresIn ?: 3600L,
        )

        val profile = fetchProfileOrNull(parsed.user.id, session.accessToken)
            ?: parsed.user.toUserProfileDto()

        return AuthResponse(
            user = profile,
            session = session,
            requiresEmailConfirmation = false,
        )
    }

    override suspend fun getCurrentUser(accessToken: String): UserProfileDto {
        val response = executeSafely {
            httpClient.get("${config.authBaseUrl}/user") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
        }

        val bodyText = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw mapSupabaseError(response.status, bodyText)
        }

        val userPayload = json.decodeFromString(SupabaseUserPayload.serializer(), bodyText)
        return fetchProfileOrNull(userPayload.id, accessToken)
            ?: userPayload.toUserProfileDto()
    }

    override suspend fun uploadAvatar(
        accessToken: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): UserProfileDto {
        val currentUser = getCurrentUser(accessToken)
        val cleanMime = mimeType
            .substringBefore(';')
            .trim()
            .lowercase()
            .let { if (it == "image/jpg") "image/jpeg" else it }
            .takeIf { it.startsWith("image/") }
            ?: "image/jpeg"

        val ext = fileName.substringAfterLast('.', "")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .takeIf { it in setOf("png", "jpg", "jpeg", "webp") }
            ?: when (cleanMime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }

        val storagePath = "${currentUser.authUserId}/profile/avatar_${UUID.randomUUID()}.$ext"
        val parsedContentType = runCatching { ContentType.parse(cleanMime) }
            .getOrDefault(ContentType.Image.JPEG)
        val uploadResponse = executeSafely {
            httpClient.post("${config.storageBaseUrl}/object/$AVATAR_BUCKET/$storagePath") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                header("x-upsert", "true")
                setBody(ByteArrayContent(bytes, parsedContentType))
            }
        }
        if (!uploadResponse.status.isSuccess()) {
            if (uploadResponse.status == HttpStatusCode.Unauthorized) {
                throw UnauthorizedException("Sessao expirada. Faca login novamente.")
            }
            throw UpstreamServiceException(
                "Nao foi possivel enviar a foto de perfil para o armazenamento (HTTP ${uploadResponse.status.value}).",
            )
        }

        val storedRef = "$STORAGE_REF_PREFIX$AVATAR_BUCKET/$storagePath"
        val updateResponse = executeSafely {
            httpClient.patch("${config.restBaseUrl}/profiles") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                header("Prefer", "return=representation")
                parameter("auth_user_id", "eq.${currentUser.authUserId}")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("avatar_url", storedRef) })
            }
        }
        if (!updateResponse.status.isSuccess()) {
            if (updateResponse.status == HttpStatusCode.Unauthorized) {
                throw UnauthorizedException("Sessao expirada. Faca login novamente.")
            }
            throw UpstreamServiceException(
                "Nao foi possivel salvar a foto no seu perfil (HTTP ${updateResponse.status.value}).",
            )
        }

        val updatedRow = runCatching {
            json.decodeFromString<List<SupabaseProfileRow>>(updateResponse.bodyAsText()).firstOrNull()
        }.getOrNull()

        val signedUrl = resolveAvatarUrl(accessToken, storedRef)
        return if (updatedRow != null) {
            UserProfileDto(
                id = updatedRow.id,
                authUserId = updatedRow.authUserId,
                name = updatedRow.fullName,
                email = updatedRow.email,
                role = updatedRow.role,
                avatarUrl = signedUrl,
            )
        } else {
            currentUser.copy(avatarUrl = signedUrl)
        }
    }

    override suspend fun logout(accessToken: String) {
        val response = executeSafely {
            httpClient.post("${config.authBaseUrl}/logout") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
        }

        if (!response.status.isSuccess() && response.status != HttpStatusCode.NoContent) {
            val bodyText = response.bodyAsText()
            throw mapSupabaseError(response.status, bodyText)
        }
    }

    private suspend fun fetchProfileOrNull(authUserId: String, accessToken: String): UserProfileDto? {
        return runCatching {
            val response = httpClient.get("${config.restBaseUrl}/profiles") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                parameter("auth_user_id", "eq.$authUserId")
                parameter("select", "id,auth_user_id,full_name,email,role,avatar_url")
            }
            if (!response.status.isSuccess()) return@runCatching null

            val rows = json.decodeFromString<List<SupabaseProfileRow>>(response.bodyAsText())
            rows.firstOrNull()?.let { row ->
                UserProfileDto(
                    id = row.id,
                    authUserId = row.authUserId,
                    name = row.fullName,
                    email = row.email,
                    role = row.role,
                    avatarUrl = resolveAvatarUrl(accessToken, row.avatarUrl),
                )
            }
        }.getOrNull()
    }

    private suspend fun resolveAvatarUrl(accessToken: String, rawAvatarUrl: String?): String? {
        val clean = rawAvatarUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!clean.startsWith(STORAGE_REF_PREFIX)) return clean
        val withoutPrefix = clean.removePrefix(STORAGE_REF_PREFIX)
        val slash = withoutPrefix.indexOf('/')
        if (slash <= 0 || slash >= withoutPrefix.lastIndex) return null
        val bucket = withoutPrefix.substring(0, slash)
        val path = withoutPrefix.substring(slash + 1)

        return runCatching {
            val res = httpClient.post("${config.storageBaseUrl}/object/sign/$bucket/$path") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("expiresIn", 86_400) })
            }
            if (!res.status.isSuccess()) return@runCatching null
            val body = json.decodeFromString<SignedUrlResponse>(res.bodyAsText())
            val signed = body.signedUrl ?: body.signedURL ?: return@runCatching null
            when {
                signed.startsWith("http://") || signed.startsWith("https://") -> signed
                signed.startsWith("/storage/v1") -> "${config.url}$signed"
                signed.startsWith("/") -> "${config.storageBaseUrl}$signed"
                else -> "${config.storageBaseUrl}/$signed"
            }
        }.getOrNull()
    }

    private companion object {
        const val AVATAR_BUCKET = "study-attachments"
        const val STORAGE_REF_PREFIX = "storage://"
    }

    private suspend fun executeSafely(block: suspend () -> HttpResponse): HttpResponse {
        return try {
            block()
        } catch (ex: Exception) {
            throw UpstreamServiceException(
                message = "Nao foi possivel conectar ao servico de autenticacao. Tente novamente em instantes.",
            )
        }
    }

    private fun mapSupabaseError(status: HttpStatusCode, rawBody: String): RuntimeException {
        val parsed = runCatching {
            json.decodeFromString(SupabaseErrorPayload.serializer(), rawBody)
        }.getOrNull()

        val errorCode = (parsed?.errorCode ?: parsed?.error ?: "").lowercase()
        val rawMessage = (parsed?.msg ?: parsed?.message ?: parsed?.errorDescription ?: "").lowercase()

        return when {
            errorCode.contains("user_already_exists") ||
                rawMessage.contains("already registered") ||
                rawMessage.contains("already exists") -> {
                ConflictException(
                    message = "Este e-mail ja esta cadastrado.",
                    fieldErrors = mapOf("email" to "Este e-mail ja esta em uso."),
                )
            }

            errorCode.contains("invalid_credentials") ||
                rawMessage.contains("invalid login credentials") -> {
                UnauthorizedException("E-mail ou senha incorretos.")
            }

            errorCode.contains("email_not_confirmed") ||
                rawMessage.contains("email not confirmed") -> {
                UnauthorizedException("Confirme seu e-mail antes de fazer login.")
            }

            errorCode.contains("weak_password") ||
                rawMessage.contains("password") && status == HttpStatusCode.UnprocessableEntity -> {
                BadRequestException("A senha nao atende aos criterios minimos de seguranca.")
            }

            errorCode.contains("over_email_send_rate_limit") ||
                status == HttpStatusCode.TooManyRequests -> {
                UpstreamServiceException(
                    message = "Muitas tentativas em sequencia. Aguarde alguns instantes e tente novamente.",
                    status = HttpStatusCode.TooManyRequests,
                )
            }

            status == HttpStatusCode.Unauthorized || status == HttpStatusCode.Forbidden -> {
                UnauthorizedException("Sessao invalida ou expirada. Faca login novamente.")
            }

            status.value in 400..499 -> {
                BadRequestException(
                    parsed?.msg ?: parsed?.message ?: "Nao foi possivel concluir a operacao de autenticacao.",
                )
            }

            else -> {
                UpstreamServiceException("Servico de autenticacao temporariamente indisponivel.")
            }
        }
    }

    private fun SupabaseUserPayload.toUserProfileDto(
        fallbackName: String? = null,
        fallbackEmail: String? = null,
    ): UserProfileDto {
        val resolvedEmail = email ?: fallbackEmail.orEmpty()
        val metadataName = userMetadata?.get("full_name")?.jsonPrimitive?.contentOrNull
            ?: userMetadata?.get("name")?.jsonPrimitive?.contentOrNull
        val resolvedName = metadataName?.takeIf { it.isNotBlank() }
            ?: fallbackName?.takeIf { it.isNotBlank() }
            ?: resolvedEmail.substringBefore('@').ifBlank { "Estudante" }

        return UserProfileDto(
            id = null,
            authUserId = id,
            name = resolvedName,
            email = resolvedEmail,
        )
    }
}

@Serializable
private data class SupabaseSignUpPayload(
    val email: String,
    val password: String,
    val data: SupabaseUserMetadataPayload,
)

@Serializable
private data class SupabaseUserMetadataPayload(
    @SerialName("full_name") val fullName: String,
)

@Serializable
private data class SupabaseLoginPayload(
    val email: String,
    val password: String,
)

@Serializable
private data class SupabaseRefreshPayload(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
private data class SupabaseSignUpResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    val user: SupabaseUserPayload? = null,
    val id: String? = null,
    val email: String? = null,
    @SerialName("user_metadata") val userMetadata: JsonObject? = null,
    val identities: List<JsonElement>? = null,
)

@Serializable
private data class SupabaseSessionResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    val user: SupabaseUserPayload,
)

@Serializable
private data class SupabaseUserPayload(
    val id: String,
    val email: String? = null,
    @SerialName("user_metadata") val userMetadata: JsonObject? = null,
    val identities: List<JsonElement>? = null,
)

@Serializable
private data class SupabaseProfileRow(
    val id: Long,
    @SerialName("auth_user_id") val authUserId: String,
    @SerialName("full_name") val fullName: String,
    val email: String,
    val role: String = "student",
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
private data class SignedUrlResponse(
    @SerialName("signedURL") val signedURL: String? = null,
    @SerialName("signedUrl") val signedUrl: String? = null,
)

@Serializable
private data class SupabaseErrorPayload(
    val error: String? = null,
    @SerialName("error_code") val errorCode: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    val msg: String? = null,
    val message: String? = null,
)
