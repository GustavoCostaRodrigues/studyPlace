package com.studyplace.api.submodules.lessons.controllers

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.core.errors.BadRequestException
import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.lessons.schemas.CreateLessonRequest
import com.studyplace.api.submodules.lessons.schemas.SaveLessonBlocksRequest
import com.studyplace.api.submodules.lessons.schemas.UpdateLessonRequest
import com.studyplace.api.submodules.lessons.services.LessonService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond

class LessonController(
    private val authResolver: AuthContextResolver,
    private val lessonService: LessonService,
) {
    suspend fun getDetail(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val lessonId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID da aula invalido.")
        val detail = lessonService.getDetail(auth, lessonId)
        call.respond(HttpStatusCode.OK, ApiResponse(success = true, data = detail))
    }

    suspend fun create(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val request = call.receive<CreateLessonRequest>()
        val created = lessonService.create(auth, request)
        call.respond(
            status = HttpStatusCode.Created,
            message = ApiResponse(success = true, message = "Aula criada.", data = created),
        )
    }

    suspend fun update(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val lessonId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID da aula invalido.")
        val request = call.receive<UpdateLessonRequest>()
        val updated = lessonService.update(auth, lessonId, request)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, message = "Aula atualizada.", data = updated),
        )
    }

    suspend fun saveBlocks(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val lessonId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID da aula invalido.")
        val request = call.receive<SaveLessonBlocksRequest>()
        val saved = lessonService.saveBlocks(auth, lessonId, request)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, message = "Anotacoes salvas.", data = saved),
        )
    }

    suspend fun delete(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val lessonId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID da aula invalido.")
        lessonService.delete(auth, lessonId)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse<Unit>(success = true, message = "Aula removida."),
        )
    }
}
