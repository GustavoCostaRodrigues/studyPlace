package com.studyplace.api.submodules.chapters.services

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.errors.NotFoundException
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.chapters.repositories.ChapterRepository
import com.studyplace.api.submodules.chapters.schemas.ChapterDto
import com.studyplace.api.submodules.chapters.schemas.CreateChapterRequest
import com.studyplace.api.submodules.chapters.schemas.UpdateChapterRequest

class ChapterService(
    private val chapterRepository: ChapterRepository,
) {
    suspend fun create(auth: AuthenticatedContext, request: CreateChapterRequest): ChapterDto {
        val title = request.title.trim()
        if (title.isEmpty() || title.length > 160) {
            throw ValidationException(
                message = "Informe um titulo valido para o capitulo (1 a 160 caracteres).",
                fieldErrors = mapOf("title" to "Titulo obrigatorio (max. 160 caracteres)."),
            )
        }
        return chapterRepository.create(auth, request.copy(title = title))
    }

    suspend fun update(auth: AuthenticatedContext, chapterId: Long, request: UpdateChapterRequest): ChapterDto {
        request.title?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > 160) {
                throw ValidationException(
                    message = "Informe um titulo valido para o capitulo.",
                    fieldErrors = mapOf("title" to "Titulo obrigatorio (max. 160 caracteres)."),
                )
            }
        }
        return chapterRepository.update(auth, chapterId, request)
            ?: throw NotFoundException("Capitulo nao encontrado.")
    }

    suspend fun delete(auth: AuthenticatedContext, chapterId: Long) {
        if (!chapterRepository.delete(auth, chapterId)) {
            throw NotFoundException("Capitulo nao encontrado.")
        }
    }
}
