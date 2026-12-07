package com.studyplace.api.core.auth

import com.studyplace.api.core.config.SupabaseConfig
import com.studyplace.api.core.errors.UnauthorizedException
import com.studyplace.api.core.errors.UpstreamServiceException
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.server.application.ApplicationCall
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class AuthenticatedContext(
    val accessToken: String,
    val authUserId: String,
    val profileId: Long,
)

interface AuthContextResolver {
    suspend fun resolve(call: ApplicationCall): AuthenticatedContext
}

class SupabaseAuthContextResolver(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : AuthContextResolver {

    private val json = SupabaseHttpClientFactory.sharedJson

    override suspend fun resolve(call: ApplicationCall): AuthenticatedContext {
        val header = call.request.headers[HttpHeaders.Authorization]
        if (header.isNullOrBlank() || !header.startsWith("Bearer ", ignoreCase = true)) {
            throw UnauthorizedException("Token de autenticacao ausente ou invalido.")
        }
        val token = header.substring(7).trim()
        if (token.isEmpty()) {
            throw UnauthorizedException("Token de autenticacao ausente ou invalido.")
        }

        val userResponse = try {
            httpClient.get("${config.authBaseUrl}/user") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        } catch (_: Exception) {
            throw UpstreamServiceException("Nao foi possivel validar a sessao no momento.")
        }

        if (!userResponse.status.isSuccess()) {
            throw UnauthorizedException("Sessao expirada ou invalida. Faca login novamente.")
        }

        val user = json.decodeFromString(AuthUserIdPayload.serializer(), userResponse.bodyAsText())

        val profileResponse = try {
            httpClient.get("${config.restBaseUrl}/profiles") {
                header("apikey", config.anonKey)
                header(HttpHeaders.Authorization, "Bearer $token")
                parameter("auth_user_id", "eq.${user.id}")
                parameter("select", "id,auth_user_id")
            }
        } catch (_: Exception) {
            throw UpstreamServiceException("Nao foi possivel carregar o perfil do usuario.")
        }

        if (!profileResponse.status.isSuccess()) {
            throw UpstreamServiceException("Tabela profiles indisponivel. Verifique se as migrations SQL foram executadas.")
        }

        val rows = json.decodeFromString<List<ProfileIdRow>>(profileResponse.bodyAsText())
        val profile = rows.firstOrNull()
            ?: throw UnauthorizedException("Perfil do usuario nao encontrado. Execute a migration 001 no Supabase.")

        return AuthenticatedContext(
            accessToken = token,
            authUserId = user.id,
            profileId = profile.id,
        )
    }
}

@Serializable
private data class AuthUserIdPayload(
    val id: String,
)

@Serializable
private data class ProfileIdRow(
    val id: Long,
    @SerialName("auth_user_id") val authUserId: String,
)
