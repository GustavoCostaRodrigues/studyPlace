package com.studyplace.api.submodules.sessions.controllers

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.sessions.schemas.CreateStudySessionRequest
import com.studyplace.api.submodules.sessions.services.StudySessionService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond

class StudySessionController(
    private val authResolver: AuthContextResolver,
    private val service: StudySessionService,
) {
    suspend fun getSummary(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val summary = service.getSummary(auth)
        call.respond(HttpStatusCode.OK, ApiResponse(success = true, data = summary))
    }

    suspend fun create(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val request = call.receive<CreateStudySessionRequest>()
        val created = service.create(auth, request)
        call.respond(
            status = HttpStatusCode.Created,
            message = ApiResponse(success = true, message = "Sessao de foco registrada.", data = created),
        )
    }
}
