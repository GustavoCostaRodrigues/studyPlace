package com.studyplace.api.submodules.attachments.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.submodules.attachments.schemas.AttachmentDto

data class AttachmentUploadCommand(
    val subjectId: Long,
    val chapterId: Long?,
    val lessonId: Long?,
    val mediaType: String,
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val durationSeconds: Int? = null,
)

interface AttachmentRepository {
    suspend fun listBySubject(auth: AuthenticatedContext, subjectId: Long): List<AttachmentDto>
    suspend fun listByLesson(auth: AuthenticatedContext, lessonId: Long): List<AttachmentDto>
    suspend fun listByIds(auth: AuthenticatedContext, ids: Set<Long>): List<AttachmentDto> = emptyList()
    suspend fun findById(auth: AuthenticatedContext, attachmentId: Long): AttachmentDto?
    suspend fun upload(auth: AuthenticatedContext, command: AttachmentUploadCommand): AttachmentDto
    suspend fun createSignedUrl(auth: AuthenticatedContext, attachmentId: Long, expiresInSeconds: Int = 3600): String?
    suspend fun delete(auth: AuthenticatedContext, attachmentId: Long): Boolean
}
