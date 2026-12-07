package com.studyplace.api.core.errors

import io.ktor.http.HttpStatusCode

sealed class ApiException(
    val status: HttpStatusCode,
    val code: String,
    override val message: String,
    val fieldErrors: Map<String, String> = emptyMap(),
) : RuntimeException(message)

class ValidationException(
    message: String = "Dados invalidos. Verifique os campos informados.",
    fieldErrors: Map<String, String> = emptyMap(),
) : ApiException(
    status = HttpStatusCode.UnprocessableEntity,
    code = "VALIDATION_ERROR",
    message = message,
    fieldErrors = fieldErrors,
)

class BadRequestException(
    message: String = "Requisicao invalida.",
) : ApiException(
    status = HttpStatusCode.BadRequest,
    code = "BAD_REQUEST",
    message = message,
)

class UnauthorizedException(
    message: String = "Nao autorizado. Faca login novamente.",
) : ApiException(
    status = HttpStatusCode.Unauthorized,
    code = "UNAUTHORIZED",
    message = message,
)

class ConflictException(
    message: String = "Registro ja existente.",
    fieldErrors: Map<String, String> = emptyMap(),
) : ApiException(
    status = HttpStatusCode.Conflict,
    code = "CONFLICT",
    message = message,
    fieldErrors = fieldErrors,
)

class NotFoundException(
    message: String = "Recurso nao encontrado.",
) : ApiException(
    status = HttpStatusCode.NotFound,
    code = "NOT_FOUND",
    message = message,
)

class UpstreamServiceException(
    message: String = "Servico externo temporariamente indisponivel.",
    status: HttpStatusCode = HttpStatusCode.BadGateway,
) : ApiException(
    status = status,
    code = "UPSTREAM_ERROR",
    message = message,
)
