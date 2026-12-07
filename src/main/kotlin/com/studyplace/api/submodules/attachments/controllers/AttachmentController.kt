package com.studyplace.api.submodules.attachments.controllers

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.core.errors.BadRequestException
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.core.schemas.ApiResponse
import com.studyplace.api.submodules.attachments.repositories.AttachmentUploadCommand
import com.studyplace.api.submodules.attachments.services.AttachmentService
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray

class AttachmentController(
    private val authResolver: AuthContextResolver,
    private val attachmentService: AttachmentService,
) {
    suspend fun upload(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val multipart = call.receiveMultipart(formFieldLimit = 30L * 1024 * 1024)

        var subjectId: Long? = null
        var chapterId: Long? = null
        var lessonId: Long? = null
        var mediaType = ""
        var durationSeconds: Int? = null
        var fileName = "anexo"
        var mimeType = "application/octet-stream"
        var fileBytes: ByteArray? = null

        multipart.forEachPart { part ->
            when (part) {
                is PartData.FormItem -> {
                    when (part.name) {
                        "subjectId" -> subjectId = part.value.trim().toLongOrNull()
                        "chapterId" -> chapterId = part.value.trim().toLongOrNull()
                        "lessonId" -> lessonId = part.value.trim().toLongOrNull()
                        "mediaType" -> mediaType = part.value.trim()
                        "durationSeconds" -> durationSeconds = part.value.trim().toIntOrNull()
                    }
                }

                is PartData.FileItem -> {
                    fileName = part.originalFileName ?: fileName
                    mimeType = part.contentType?.toString() ?: mimeType
                    fileBytes = part.provider().readRemaining().readByteArray()
                }

                else -> Unit
            }
            part.dispose()
        }

        val resolvedSubjectId = subjectId
            ?: throw ValidationException("Campo subjectId obrigatorio para enviar anexo.")
        val bytes = fileBytes
            ?: throw ValidationException("Nenhum arquivo enviado na requisicao multipart.")

        val created = attachmentService.upload(
            auth = auth,
            command = AttachmentUploadCommand(
                subjectId = resolvedSubjectId,
                chapterId = chapterId,
                lessonId = lessonId,
                mediaType = mediaType,
                fileName = fileName,
                mimeType = mimeType,
                bytes = bytes,
                durationSeconds = durationSeconds,
            ),
        )

        call.respond(
            status = HttpStatusCode.Created,
            message = ApiResponse(success = true, message = "Anexo enviado com sucesso.", data = created),
        )
    }

    suspend fun getSignedUrl(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val attachmentId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID do anexo invalido.")
        val signed = attachmentService.getSignedUrl(auth, attachmentId)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse(success = true, data = signed),
        )
    }

    suspend fun delete(call: ApplicationCall) {
        val auth = authResolver.resolve(call)
        val attachmentId = call.parameters["id"]?.toLongOrNull()
            ?: throw BadRequestException("ID do anexo invalido.")
        attachmentService.delete(auth, attachmentId)
        call.respond(
            status = HttpStatusCode.OK,
            message = ApiResponse<Unit>(success = true, message = "Anexo removido."),
        )
    }
}
