package com.studyplace.api.submodules.chapters.controllers

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.core.errors.BadRequestException
import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.chapters.schemas.CreateChapterRequest
import com.studyplace.api.submodules.chapters.schemas.UpdateChapterRequest
import com.studyplace.api.submodules.chapters.services.ChapterService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond

class ChapterController(
    private val authResolver: AuthContextResolver,
    private val chapterService: ChapterService,
) {
    suspend fun create(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val request = call.receive<CreateChapterRequest>()
        val created = chapterService.create(auth, request)
        call.respond(
            status = HttpStatusCode.Created,
            message = ApiResponse(success = true, message = "Capitulo criado.", data = created),
        )
    }

    suspend fun update(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val chapterId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID do capitulo invalido.")
        val request = call.receive<UpdateChapterRequest>()
        val updated = chapterService.update(auth, chapterId, request)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, message = "Capitulo atualizado.", data = updated),
        )
    }

    suspend fun delete(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val chapterId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID do capitulo invalido.")
        chapterService.delete(auth, chapterId)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse<Unit>(success = true, message = "Capitulo removido."),
        )
    }
}
