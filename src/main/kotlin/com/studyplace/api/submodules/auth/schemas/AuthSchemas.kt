package com.studyplace.api.submodules.auth.schemas

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    val confirmPassword: String,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String,
)

@Serializable
data class UserProfileDto(
    val id: Long? = null,
    val authUserId: String,
    val name: String,
    val email: String,
    val role: String = "student",
    val avatarUrl: String? = null,
)

@Serializable
data class AuthSessionDto(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long,
)

@Serializable
data class AuthResponse(
    val user: UserProfileDto,
    val session: AuthSessionDto? = null,
    val requiresEmailConfirmation: Boolean = false,
)
