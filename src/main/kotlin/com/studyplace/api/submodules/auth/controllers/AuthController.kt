package com.studyplace.api.submodules.auth.controllers

import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.auth.schemas.LoginRequest
import com.studyplace.api.submodules.auth.schemas.RefreshTokenRequest
import com.studyplace.api.submodules.auth.schemas.RegisterRequest
import com.studyplace.api.submodules.auth.services.AuthService
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray

class AuthController(
    private val authService: AuthService,
) {
    suspend fun register(call: ApplicationCall) {
        val request = call.receive<RegisterRequest>()
        val result = authService.register(request)
        val message = if (result.requiresEmailConfirmation) {
            "Conta criada com sucesso! Verifique seu e-mail para confirmar o cadastro."
        } else {
            "Conta criada com sucesso!"
        }

        call.respond(
            status = HttpStatusCode.Created,
            message = ApiResponse(
                success = true,
                message = message,
                data = result,
            ),
        )
    }

    suspend fun login(call: ApplicationCall) {
        val request = call.receive<LoginRequest>()
        val result = authService.login(request)

        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(
                success = true,
                message = "Login realizado com sucesso.",
                data = result,
            ),
        )
    }

    suspend fun refresh(call: ApplicationCall) {
        val request = call.receive<RefreshTokenRequest>()
        val result = authService.refreshSession(request)

        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(
                success = true,
                message = "Sessao renovada com sucesso.",
                data = result,
            ),
        )
    }

    suspend fun me(call: ApplicationCall) {
        val user = authService.getCurrentUser(call.request.headers[HttpHeaders.Authorization])

        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(
                success = true,
                data = user,
            ),
        )
    }

    suspend fun uploadAvatar(call: ApplicationCall) {
        val multipart = call.receiveMultipart(formFieldLimit = 10L * 1024L * 1024L)
        var fileName = "avatar.jpg"
        var mimeType = "image/jpeg"
        var bytes: ByteArray? = null

        multipart.forEachPart { part ->
            if (part is PartData.FileItem) {
                fileName = part.originalFileName?.takeIf { it.isNotBlank() } ?: fileName
                mimeType = part.contentType?.withoutParameters()?.toString() ?: mimeType
                bytes = part.provider().readRemaining().readByteArray()
            }
            part.dispose()
        }

        val fileBytes = bytes ?: throw ValidationException("Nenhuma imagem recebida para foto de perfil.")
        val updatedUser = authService.uploadAvatar(
            authorizationHeader = call.request.headers[HttpHeaders.Authorization],
            fileName = fileName,
            mimeType = mimeType,
            bytes = fileBytes,
        )

        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(
                success = true,
                message = "Foto de perfil atualizada com sucesso.",
                data = updatedUser,
            ),
        )
    }

    suspend fun logout(call: ApplicationCall) {
        authService.logout(call.request.headers[HttpHeaders.Authorization])

        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse<Unit>(
                success = true,
                message = "Sessao encerrada com sucesso.",
            ),
        )
    }
}
