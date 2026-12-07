package com.studyplace.api.submodules.auth.controllers

import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.auth.schemas.LoginRequest
import com.studyplace.api.submodules.auth.schemas.RefreshTokenRequest
import com.studyplace.api.submodules.auth.schemas.RegisterRequest
import com.studyplace.api.submodules.auth.services.AuthService
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond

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
