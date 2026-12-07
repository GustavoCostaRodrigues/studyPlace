package com.studyplace.api.submodules.agenda.controllers

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.agenda.schemas.CreateAgendaEventRequest
import com.studyplace.api.submodules.agenda.schemas.UpdateAgendaEventRequest
import com.studyplace.api.submodules.agenda.services.AgendaService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond

class AgendaController(
    private val authResolver: AuthContextResolver,
    private val service: AgendaService,
) {
    suspend fun list(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val events = service.list(auth)
        call.respond(HttpStatusCode.OK, ApiResponse(success = true, data = events))
    }

    suspend fun create(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val request = call.receive<CreateAgendaEventRequest>()
        val created = service.create(auth, request)
        call.respond(
            status = HttpStatusCode.Created,
            message = ApiResponse(success = true, message = "Compromisso salvo na agenda.", data = created),
        )
    }

    suspend fun update(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val eventId = call.parameters["id"]?.toLongOrNull()
            ?: throw ValidationException("ID do compromisso invalido.")
        val request = call.receive<UpdateAgendaEventRequest>()
        val updated = service.update(auth, eventId, request)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, message = "Compromisso atualizado.", data = updated),
        )
    }

    suspend fun delete(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val eventId = call.parameters["id"]?.toLongOrNull()
            ?: throw ValidationException("ID do compromisso invalido.")
        service.delete(auth, eventId)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, message = "Compromisso removido.", data = mapOf("deletedId" to eventId)),
        )
    }
}
