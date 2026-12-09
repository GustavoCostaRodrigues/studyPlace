package com.studyplace.api.submodules.auth.services

import com.studyplace.api.core.errors.UnauthorizedException
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.auth.repositories.AuthRepository
import com.studyplace.api.submodules.auth.schemas.AuthResponse
import com.studyplace.api.submodules.auth.schemas.LoginRequest
import com.studyplace.api.submodules.auth.schemas.RefreshTokenRequest
import com.studyplace.api.submodules.auth.schemas.RegisterRequest
import com.studyplace.api.submodules.auth.schemas.UserProfileDto

class AuthService(
    private val authRepository: AuthRepository,
) {
    suspend fun register(request: RegisterRequest): AuthResponse {
        val normalizedName = request.name.trim()
        val normalizedEmail = request.email.trim().lowercase()
        val fieldErrors = LinkedHashMap<String, String>()

        if (normalizedName.length < MIN_NAME_LENGTH) {
            fieldErrors["name"] = "Informe seu nome completo (minimo de $MIN_NAME_LENGTH caracteres)."
        } else if (normalizedName.length > MAX_NAME_LENGTH) {
            fieldErrors["name"] = "O nome pode ter no maximo $MAX_NAME_LENGTH caracteres."
        }

        if (normalizedEmail.isEmpty()) {
            fieldErrors["email"] = "Informe seu e-mail."
        } else if (!EMAIL_REGEX.matches(normalizedEmail)) {
            fieldErrors["email"] = "Informe um endereco de e-mail valido."
        }

        if (request.password.length < MIN_PASSWORD_LENGTH) {
            fieldErrors["password"] = "A senha deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres."
        } else if (!request.password.any { it.isLetter() } || !request.password.any { it.isDigit() }) {
            fieldErrors["password"] = "A senha deve conter pelo menos uma letra e um numero."
        }

        if (request.confirmPassword.isBlank()) {
            fieldErrors["confirmPassword"] = "Confirme sua senha."
        } else if (request.password != request.confirmPassword) {
            fieldErrors["confirmPassword"] = "As senhas nao coincidem."
        }

        if (fieldErrors.isNotEmpty()) {
            throw ValidationException(
                message = "Revise os campos do cadastro antes de continuar.",
                fieldErrors = fieldErrors,
            )
        }

        return authRepository.register(
            name = normalizedName,
            email = normalizedEmail,
            password = request.password,
        )
    }

    suspend fun login(request: LoginRequest): AuthResponse {
        val normalizedEmail = request.email.trim().lowercase()
        val fieldErrors = LinkedHashMap<String, String>()

        if (normalizedEmail.isEmpty()) {
            fieldErrors["email"] = "Informe seu e-mail."
        } else if (!EMAIL_REGEX.matches(normalizedEmail)) {
            fieldErrors["email"] = "Informe um endereco de e-mail valido."
        }

        if (request.password.isEmpty()) {
            fieldErrors["password"] = "Informe sua senha."
        }

        if (fieldErrors.isNotEmpty()) {
            throw ValidationException(
                message = "Preencha e-mail e senha validos para entrar.",
                fieldErrors = fieldErrors,
            )
        }

        return authRepository.login(
            email = normalizedEmail,
            password = request.password,
        )
    }

    suspend fun refreshSession(request: RefreshTokenRequest): AuthResponse {
        val token = request.refreshToken.trim()
        if (token.isEmpty()) {
            throw ValidationException(
                message = "Refresh token obrigatorio.",
                fieldErrors = mapOf("refreshToken" to "Informe o refresh token."),
            )
        }
        return authRepository.refreshSession(token)
    }

    suspend fun getCurrentUser(authorizationHeader: String?): UserProfileDto {
        val accessToken = extractBearerToken(authorizationHeader)
        return authRepository.getCurrentUser(accessToken)
    }

    suspend fun uploadAvatar(
        authorizationHeader: String?,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): UserProfileDto {
        val accessToken = extractBearerToken(authorizationHeader)
        if (bytes.isEmpty()) {
            throw ValidationException("Selecione uma imagem valida para a foto de perfil.")
        }
        if (bytes.size > MAX_AVATAR_BYTES) {
            throw ValidationException("A foto de perfil pode ter no maximo 8 MB.")
        }
        val normalizedMime = mimeType.trim().lowercase().ifEmpty { "image/jpeg" }
        if (!normalizedMime.startsWith("image/")) {
            throw ValidationException("Envie um arquivo de imagem (PNG, JPG ou WEBP).")
        }
        return authRepository.uploadAvatar(
            accessToken = accessToken,
            fileName = fileName.trim().ifEmpty { "avatar.jpg" },
            mimeType = normalizedMime,
            bytes = bytes,
        )
    }

    suspend fun logout(authorizationHeader: String?) {
        val accessToken = extractBearerToken(authorizationHeader)
        authRepository.logout(accessToken)
    }

    private fun extractBearerToken(authorizationHeader: String?): String {
        if (authorizationHeader.isNullOrBlank() || !authorizationHeader.startsWith("Bearer ", ignoreCase = true)) {
            throw UnauthorizedException("Token de autenticacao ausente ou invalido.")
        }
        val token = authorizationHeader.substring(7).trim()
        if (token.isEmpty()) {
            throw UnauthorizedException("Token de autenticacao ausente ou invalido.")
        }
        return token
    }

    private companion object {
        const val MIN_NAME_LENGTH = 2
        const val MAX_NAME_LENGTH = 120
        const val MIN_PASSWORD_LENGTH = 8
        const val MAX_AVATAR_BYTES = 8 * 1024 * 1024
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
