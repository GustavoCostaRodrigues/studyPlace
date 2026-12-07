package com.studyplace.api.submodules.lessons.services

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.errors.NotFoundException
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.attachments.repositories.AttachmentRepository
import com.studyplace.api.submodules.lessons.repositories.LessonRepository
import com.studyplace.api.submodules.lessons.schemas.CreateLessonRequest
import com.studyplace.api.submodules.lessons.schemas.LessonBlockInput
import com.studyplace.api.submodules.lessons.schemas.LessonDetailResponse
import com.studyplace.api.submodules.lessons.schemas.LessonSummaryDto
import com.studyplace.api.submodules.lessons.schemas.SaveLessonBlocksRequest
import com.studyplace.api.submodules.lessons.schemas.UpdateLessonRequest

class LessonService(
    private val lessonRepository: LessonRepository,
    private val attachmentRepository: AttachmentRepository,
) {
    suspend fun getDetail(auth: AuthenticatedContext, lessonId: Long): LessonDetailResponse {
        val lesson = lessonRepository.findById(auth, lessonId)
            ?: throw NotFoundException("Aula nao encontrada.")

        val subjectAttachments = attachmentRepository.listBySubject(auth, lesson.subjectId)
        val attachmentById = subjectAttachments.associateBy { it.id }
        val blocks = lessonRepository.listBlocks(auth, lessonId).map { block ->
            block.copy(attachment = block.attachmentId?.let(attachmentById::get))
        }
        val referencedIds = blocks.mapNotNull { it.attachmentId }.toSet()
        val attachments = subjectAttachments.filter { it.lessonId == lessonId || it.id in referencedIds }

        return LessonDetailResponse(
            lesson = lesson,
            blocks = blocks,
            attachments = attachments,
        )
    }

    suspend fun create(auth: AuthenticatedContext, request: CreateLessonRequest): LessonDetailResponse {
        val title = request.title.trim()
        if (title.isEmpty() || title.length > 200) {
            throw ValidationException(
                message = "Informe um titulo valido para a aula (1 a 200 caracteres).",
                fieldErrors = mapOf("title" to "Titulo obrigatorio (max. 200 caracteres)."),
            )
        }

        val lesson = lessonRepository.create(auth, request.copy(title = title))
        val initialBlocks = lessonRepository.replaceBlocks(
            auth = auth,
            lessonId = lesson.id,
            blocks = listOf(
                LessonBlockInput(
                    blockType = "text",
                    position = 0,
                    textContent = "",
                ),
            ),
        )

        return LessonDetailResponse(
            lesson = lesson,
            blocks = initialBlocks,
            attachments = emptyList(),
        )
    }

    suspend fun update(auth: AuthenticatedContext, lessonId: Long, request: UpdateLessonRequest): LessonSummaryDto {
        request.title?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > 200) {
                throw ValidationException(
                    message = "Informe um titulo valido para a aula.",
                    fieldErrors = mapOf("title" to "Titulo obrigatorio (max. 200 caracteres)."),
                )
            }
        }
        return lessonRepository.update(auth, lessonId, request)
            ?: throw NotFoundException("Aula nao encontrada.")
    }

    suspend fun saveBlocks(
        auth: AuthenticatedContext,
        lessonId: Long,
        request: SaveLessonBlocksRequest,
    ): LessonDetailResponse {
        val lesson = lessonRepository.findById(auth, lessonId)
            ?: throw NotFoundException("Aula nao encontrada.")

        val normalizedBlocks = request.blocks.mapIndexed { index, input ->
            val type = input.blockType.trim().lowercase()
            if (type !in VALID_BLOCK_TYPES) {
                throw ValidationException("Tipo de bloco invalido: '${input.blockType}'.")
            }
            input.copy(blockType = type, position = index)
        }

        val saved = lessonRepository.replaceBlocks(auth, lessonId, normalizedBlocks)
        val subjectAttachments = attachmentRepository.listBySubject(auth, lesson.subjectId)
        val attachmentById = subjectAttachments.associateBy { it.id }
        val referencedIds = saved.mapNotNull { it.attachmentId }.toSet()
        val attachments = subjectAttachments.filter { it.lessonId == lessonId || it.id in referencedIds }

        return LessonDetailResponse(
            lesson = lesson,
            blocks = saved.map { block -> block.copy(attachment = block.attachmentId?.let(attachmentById::get)) },
            attachments = attachments,
        )
    }

    suspend fun delete(auth: AuthenticatedContext, lessonId: Long) {
        if (!lessonRepository.delete(auth, lessonId)) {
            throw NotFoundException("Aula nao encontrada.")
        }
    }

    private companion object {
        val VALID_BLOCK_TYPES = setOf("heading", "text", "checklist", "image", "audio", "file")
    }
}
