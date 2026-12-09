package com.studyplace.api.submodules.auth

import com.studyplace.api.core.errors.UnauthorizedException
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.auth.repositories.AuthRepository
import com.studyplace.api.submodules.auth.schemas.AuthResponse
import com.studyplace.api.submodules.auth.schemas.AuthSessionDto
import com.studyplace.api.submodules.auth.schemas.LoginRequest
import com.studyplace.api.submodules.auth.schemas.RegisterRequest
import com.studyplace.api.submodules.auth.schemas.UserProfileDto
import com.studyplace.api.submodules.auth.services.AuthService
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AuthServiceTest {

    private class FakeAuthRepository : AuthRepository {
        var lastRegisteredName: String? = null
        var lastRegisteredEmail: String? = null

        override suspend fun register(name: String, email: String, password: String): AuthResponse {
            lastRegisteredName = name
            lastRegisteredEmail = email
            return AuthResponse(
                user = UserProfileDto(id = 1L, authUserId = "00000000-0000-0000-0000-000000000001", name = name, email = email),
                session = AuthSessionDto(
                    accessToken = "access-token",
                    refreshToken = "refresh-token",
                    expiresIn = 3600,
                ),
            )
        }

        override suspend fun login(email: String, password: String): AuthResponse =
            AuthResponse(
                user = UserProfileDto(id = 1L, authUserId = "00000000-0000-0000-0000-000000000001", name = "Maria Silva", email = email),
                session = AuthSessionDto(
                    accessToken = "access-token",
                    refreshToken = "refresh-token",
                    expiresIn = 3600,
                ),
            )

        override suspend fun refreshSession(refreshToken: String): AuthResponse =
            login("maria@studyplace.com", "Senha123")

        override suspend fun getCurrentUser(accessToken: String): UserProfileDto =
            UserProfileDto(id = 1L, authUserId = "00000000-0000-0000-0000-000000000001", name = "Maria Silva", email = "maria@studyplace.com")

        override suspend fun uploadAvatar(
            accessToken: String,
            fileName: String,
            mimeType: String,
            bytes: ByteArray,
        ): UserProfileDto = getCurrentUser(accessToken).copy(avatarUrl = "https://example.com/$fileName")

        override suspend fun logout(accessToken: String) = Unit
    }

    @Test
    fun `register normalizes input and succeeds when payload is valid`() = runTest {
        val repo = FakeAuthRepository()
        val service = AuthService(repo)

        val response = service.register(
            RegisterRequest(
                name = "  Maria Silva  ",
                email = "  MARIA@StudyPlace.com  ",
                password = "Password123",
                confirmPassword = "Password123",
            ),
        )

        assertEquals("Maria Silva", repo.lastRegisteredName)
        assertEquals("maria@studyplace.com", repo.lastRegisteredEmail)
        assertEquals("Maria Silva", response.user.name)
    }

    @Test
    fun `register fails when passwords do not match`() = runTest {
        val service = AuthService(FakeAuthRepository())

        val error = assertFailsWith<ValidationException> {
            service.register(
                RegisterRequest(
                    name = "Maria Silva",
                    email = "maria@studyplace.com",
                    password = "Password123",
                    confirmPassword = "Password456",
                ),
            )
        }

        assertTrue(error.fieldErrors.containsKey("confirmPassword"))
    }

    @Test
    fun `register fails when required fields are invalid`() = runTest {
        val service = AuthService(FakeAuthRepository())

        val error = assertFailsWith<ValidationException> {
            service.register(
                RegisterRequest(
                    name = "A",
                    email = "email-invalido",
                    password = "123",
                    confirmPassword = "",
                ),
            )
        }

        assertTrue(error.fieldErrors.containsKey("name"))
        assertTrue(error.fieldErrors.containsKey("email"))
        assertTrue(error.fieldErrors.containsKey("password"))
        assertTrue(error.fieldErrors.containsKey("confirmPassword"))
    }

    @Test
    fun `login fails with invalid email`() = runTest {
        val service = AuthService(FakeAuthRepository())

        val error = assertFailsWith<ValidationException> {
            service.login(LoginRequest(email = "invalido", password = "Password123"))
        }

        assertTrue(error.fieldErrors.containsKey("email"))
    }

    @Test
    fun `me rejects missing bearer token`() = runTest {
        val service = AuthService(FakeAuthRepository())

        assertFailsWith<UnauthorizedException> {
            service.getCurrentUser(null)
        }
    }
}
