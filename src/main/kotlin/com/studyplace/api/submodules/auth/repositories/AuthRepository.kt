package com.studyplace.api.submodules.auth.repositories

import com.studyplace.api.submodules.auth.schemas.AuthResponse
import com.studyplace.api.submodules.auth.schemas.UserProfileDto

interface AuthRepository {
    suspend fun register(name: String, email: String, password: String): AuthResponse
    suspend fun login(email: String, password: String): AuthResponse
    suspend fun refreshSession(refreshToken: String): AuthResponse
    suspend fun getCurrentUser(accessToken: String): UserProfileDto
    suspend fun uploadAvatar(
        accessToken: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): UserProfileDto
    suspend fun logout(accessToken: String)
}
