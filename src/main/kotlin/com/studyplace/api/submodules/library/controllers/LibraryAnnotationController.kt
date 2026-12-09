package com.studyplace.api.submodules.library.controllers

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.library.schemas.UpsertLibraryPageAnnotationRequest
import com.studyplace.api.submodules.library.services.LibraryAnnotationService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond

class LibraryAnnotationController(
    private val authResolver: AuthContextResolver,
    private val service: LibraryAnnotationService,
) {
    suspend fun listByBook(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val bookId = call.request.queryParameters["bookId"]?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw ValidationException("Parametro bookId obrigatorio.")
        val items = service.listByBook(auth, bookId)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, data = items),
        )
    }

    suspend fun upsertPage(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val request = call.receive<UpsertLibraryPageAnnotationRequest>()
        val saved = service.upsertPage(auth, request)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, message = "Anotacoes salvas.", data = saved),
        )
    }
}
