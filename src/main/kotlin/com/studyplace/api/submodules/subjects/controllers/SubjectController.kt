package com.studyplace.api.submodules.subjects.controllers

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.core.errors.BadRequestException
import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.subjects.schemas.CreateSubjectRequest
import com.studyplace.api.submodules.subjects.schemas.UpdateSubjectRequest
import com.studyplace.api.submodules.subjects.services.SubjectService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond

class SubjectController(
    private val authResolver: AuthContextResolver,
    private val subjectService: SubjectService,
) {
    suspend fun list(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val subjects = subjectService.list(auth)
        call.respond(HttpStatusCode.OK, ApiResponse(success = true, data = subjects))
    }

    suspend fun getTree(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val subjectId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID da materia invalido.")
        val tree = subjectService.getTree(auth, subjectId)
        call.respond(HttpStatusCode.OK, ApiResponse(success = true, data = tree))
    }

    suspend fun create(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val request = call.receive<CreateSubjectRequest>()
        val created = subjectService.create(auth, request)
        call.respond(
            status = HttpStatusCode.Created,
            message = ApiResponse(success = true, message = "Materia criada.", data = created),
        )
    }

    suspend fun update(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val subjectId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID da materia invalido.")
        val request = call.receive<UpdateSubjectRequest>()
        val updated = subjectService.update(auth, subjectId, request)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, message = "Materia atualizada.", data = updated),
        )
    }

    suspend fun delete(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val subjectId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID da materia invalido.")
        subjectService.delete(auth, subjectId)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse<Unit>(success = true, message = "Materia removida."),
        )
    }
}
