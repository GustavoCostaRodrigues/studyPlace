package com.studyplace.api.submodules.attachments.services

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.errors.NotFoundException
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.attachments.repositories.AttachmentRepository
import com.studyplace.api.submodules.attachments.repositories.AttachmentUploadCommand
import com.studyplace.api.submodules.attachments.schemas.AttachmentDto
import com.studyplace.api.submodules.attachments.schemas.AttachmentSignedUrlResponse

class AttachmentService(
    private val attachmentRepository: AttachmentRepository,
) {
    suspend fun upload(auth: AuthenticatedContext, command: AttachmentUploadCommand): AttachmentDto {
        if (command.chapterId == null && command.lessonId == null) {
            throw ValidationException("O anexo deve pertencer a um capitulo ou a uma aula.")
        }
        if (command.bytes.isEmpty()) {
            throw ValidationException("O arquivo enviado esta vazio.")
        }
        if (command.bytes.size > MAX_FILE_SIZE_BYTES) {
            throw ValidationException("Arquivo excede o limite maximo de 25 MB.")
        }

        val resolvedMediaType = resolveMediaType(command.mediaType, command.mimeType, command.fileName)
        return attachmentRepository.upload(
            auth = auth,
            command = command.copy(
                mediaType = resolvedMediaType,
                fileName = command.fileName.trim().ifBlank { "anexo" },
                mimeType = command.mimeType.ifBlank { "application/octet-stream" },
            ),
        )
    }

    suspend fun getSignedUrl(auth: AuthenticatedContext, attachmentId: Long): AttachmentSignedUrlResponse {
        val url = attachmentRepository.createSignedUrl(auth, attachmentId, DEFAULT_URL_TTL_SECONDS)
            ?: throw NotFoundException("Anexo nao encontrado.")
        return AttachmentSignedUrlResponse(
            id = attachmentId,
            signedUrl = url,
            expiresInSeconds = DEFAULT_URL_TTL_SECONDS,
        )
    }

    suspend fun delete(auth: AuthenticatedContext, attachmentId: Long) {
        if (!attachmentRepository.delete(auth, attachmentId)) {
            throw NotFoundException("Anexo nao encontrado.")
        }
    }

    private fun resolveMediaType(requested: String, mimeType: String, fileName: String): String {
        val normalized = requested.trim().lowercase()
        if (normalized in setOf("image", "audio", "document")) return normalized

        val lowerMime = mimeType.lowercase()
        val lowerName = fileName.lowercase()
        return when {
            lowerMime.startsWith("image/") ||
                lowerName.endsWith(".png") ||
                lowerName.endsWith(".jpg") ||
                lowerName.endsWith(".jpeg") ||
                lowerName.endsWith(".webp") -> "image"

            lowerMime.startsWith("audio/") ||
                lowerName.endsWith(".mp3") ||
                lowerName.endsWith(".wav") ||
                lowerName.endsWith(".m4a") ||
                lowerName.endsWith(".ogg") ||
                lowerName.endsWith(".aac") -> "audio"

            else -> "document"
        }
    }

    private companion object {
        const val MAX_FILE_SIZE_BYTES = 25 * 1024 * 1024 // 25 MB
        const val DEFAULT_URL_TTL_SECONDS = 3600
    }
}
