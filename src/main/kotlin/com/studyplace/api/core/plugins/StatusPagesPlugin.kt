package com.studyplace.api.core.plugins

import com.studyplace.api.core.errors.ApiException
import com.studyplace.api.core.schemas.ApiErrorResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<ApiException> { call, cause ->
            call.respond(
                status = cause.status,
                message = ApiErrorResponse(
                    code = cause.code,
                    message = cause.message,
                    fieldErrors = cause.fieldErrors,
                ),
            )
        }

        exception<BadRequestException> { call, _ ->
            call.respond(
                status = HttpStatusCode.BadRequest,
                message = ApiErrorResponse(
                    code = "INVALID_PAYLOAD",
                    message = "Corpo da requisicao invalido ou malformado.",
                ),
            )
        }

        exception<ContentTransformationException> { call, _ ->
            call.respond(
                status = HttpStatusCode.BadRequest,
                message = ApiErrorResponse(
                    code = "INVALID_JSON",
                    message = "Nao foi possivel interpretar o JSON enviado.",
                ),
            )
        }

        exception<Throwable> { call, cause ->
            this@configureStatusPages.log.error("Erro inesperado ao processar requisicao", cause)
            call.respond(
                status = HttpStatusCode.InternalServerError,
                message = ApiErrorResponse(
                    code = "INTERNAL_ERROR",
                    message = "Ocorreu um erro interno no servidor.",
                ),
            )
        }
    }
}
