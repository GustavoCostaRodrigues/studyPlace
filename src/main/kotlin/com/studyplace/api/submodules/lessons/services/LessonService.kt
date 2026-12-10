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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class LessonService(
    private val lessonRepository: LessonRepository,
    private val attachmentRepository: AttachmentRepository,
) {
    suspend fun getDetail(auth: AuthenticatedContext, lessonId: Long): LessonDetailResponse = coroutineScope {
        val lessonDeferred = async { lessonRepository.findById(auth, lessonId) }
        val blocksDeferred = async { lessonRepository.listBlocks(auth, lessonId) }
        val lessonAttachmentsDeferred = async { attachmentRepository.listByLesson(auth, lessonId) }

        val lesson = lessonDeferred.await()
            ?: throw NotFoundException("Aula nao encontrada.")
        val rawBlocks = blocksDeferred.await()
        val lessonAttachments = lessonAttachmentsDeferred.await()

        val lessonAttachmentIds = lessonAttachments.map { it.id }.toSet()
        val referencedIds = rawBlocks.mapNotNull { it.attachmentId }.toSet()
        val missingIds = referencedIds - lessonAttachmentIds
        val extraAttachments = if (missingIds.isNotEmpty()) {
            attachmentRepository.listByIds(auth, missingIds).ifEmpty {
                attachmentRepository.listBySubject(auth, lesson.subjectId).filter { it.id in missingIds }
            }
        } else {
            emptyList()
        }

        val allAttachments = (lessonAttachments + extraAttachments).distinctBy { it.id }
        val attachmentById = allAttachments.associateBy { it.id }
        val blocks = rawBlocks.map { block ->
            block.copy(attachment = block.attachmentId?.let(attachmentById::get))
        }

        LessonDetailResponse(
            lesson = lesson,
            blocks = blocks,
            attachments = allAttachments,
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
    ): LessonDetailResponse = coroutineScope {
        val normalizedBlocks = request.blocks.mapIndexed { index, input ->
            val type = input.blockType.trim().lowercase()
            if (type !in VALID_BLOCK_TYPES) {
                throw ValidationException("Tipo de bloco invalido: '${input.blockType}'.")
            }
            input.copy(blockType = type, position = index)
        }

        val lesson = lessonRepository.findById(auth, lessonId)
            ?: throw NotFoundException("Aula nao encontrada.")

        val savedDeferred = async { lessonRepository.replaceBlocks(auth, lessonId, normalizedBlocks) }
        val lessonAttachmentsDeferred = async { attachmentRepository.listByLesson(auth, lessonId) }

        val saved = savedDeferred.await()
        val lessonAttachments = lessonAttachmentsDeferred.await()
        val lessonAttachmentIds = lessonAttachments.map { it.id }.toSet()
        val referencedIds = saved.mapNotNull { it.attachmentId }.toSet()
        val missingIds = referencedIds - lessonAttachmentIds
        val extraAttachments = if (missingIds.isNotEmpty()) {
            attachmentRepository.listByIds(auth, missingIds).ifEmpty {
                attachmentRepository.listBySubject(auth, lesson.subjectId).filter { it.id in missingIds }
            }
        } else {
            emptyList()
        }

        val allAttachments = (lessonAttachments + extraAttachments).distinctBy { it.id }
        val attachmentById = allAttachments.associateBy { it.id }

        LessonDetailResponse(
            lesson = lesson,
            blocks = saved.map { block -> block.copy(attachment = block.attachmentId?.let(attachmentById::get)) },
            attachments = allAttachments,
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
