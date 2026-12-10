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
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

data class AuthenticatedContext(
    val accessToken: String,
    val authUserId: String,
    val profileId: Long,
)

interface AuthContextResolver {
    suspend fun resolve(call: ApplicationCall): AuthenticatedContext
}

private data class CachedVerifiedAuth(
    val authUserId: String,
    val profileId: Long,
    val expiresAtMs: Long,
)

class SupabaseAuthContextResolver(
    private val httpClient: HttpClient,
    private val config: SupabaseConfig,
) : AuthContextResolver {

    private val json = SupabaseHttpClientFactory.sharedJson
    // Cache curto em memória apenas para tokens recém-verificados pelo Supabase Auth (máx. 60s, limitado pelo exp do JWT).
    // Toda consulta ao Postgres/Storage continua enviando o JWT do usuário e passando pela RLS do Supabase.
    private val verifiedTokenCache = ConcurrentHashMap<String, CachedVerifiedAuth>()

    override suspend fun resolve(call: ApplicationCall): AuthenticatedContext {
        val header = call.request.headers[HttpHeaders.Authorization]
        if (header.isNullOrBlank() || !header.startsWith("Bearer ", ignoreCase = true)) {
            throw UnauthorizedException("Token de autenticacao ausente ou invalido.")
        }
        val token = header.substring(7).trim()
        if (token.isEmpty()) {
            throw UnauthorizedException("Token de autenticacao ausente ou invalido.")
        }

        val nowMs = System.currentTimeMillis()
        val tokenHash = sha256Hex(token)
        val cached = verifiedTokenCache[tokenHash]
        if (cached != null && nowMs < cached.expiresAtMs) {
            return AuthenticatedContext(
                accessToken = token,
                authUserId = cached.authUserId,
                profileId = cached.profileId,
            )
        } else if (cached != null) {
            verifiedTokenCache.remove(tokenHash)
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

        val jwtExpMs = extractJwtExpirationMs(token)
        val cacheUntilMs = if (jwtExpMs != null) {
            minOf(nowMs + AUTH_CACHE_TTL_MS, jwtExpMs - JWT_EXP_SAFETY_MARGIN_MS)
        } else {
            nowMs + AUTH_CACHE_TTL_MS
        }
        if (cacheUntilMs > nowMs) {
            if (verifiedTokenCache.size >= MAX_CACHE_ENTRIES) {
                verifiedTokenCache.entries.removeIf { nowMs >= it.value.expiresAtMs }
                if (verifiedTokenCache.size >= MAX_CACHE_ENTRIES) {
                    verifiedTokenCache.clear()
                }
            }
            verifiedTokenCache[tokenHash] = CachedVerifiedAuth(
                authUserId = user.id,
                profileId = profile.id,
                expiresAtMs = cacheUntilMs,
            )
        }

        return AuthenticatedContext(
            accessToken = token,
            authUserId = user.id,
            profileId = profile.id,
        )
    }

    private fun extractJwtExpirationMs(token: String): Long? = runCatching {
        val parts = token.split('.')
        if (parts.size < 2) return null
        val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
        val payloadObj = json.parseToJsonElement(String(payloadBytes, Charsets.UTF_8)).jsonObject
        val expSec = payloadObj["exp"]?.jsonPrimitive?.longOrNull ?: return null
        expSec * 1_000L
    }.getOrNull()

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val AUTH_CACHE_TTL_MS = 60_000L
        const val JWT_EXP_SAFETY_MARGIN_MS = 10_000L
        const val MAX_CACHE_ENTRIES = 512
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
