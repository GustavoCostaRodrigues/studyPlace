package com.studyplace.api.submodules.chapters.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.submodules.chapters.schemas.ChapterDto
import com.studyplace.api.submodules.chapters.schemas.CreateChapterRequest
import com.studyplace.api.submodules.chapters.schemas.UpdateChapterRequest

interface ChapterRepository {
    suspend fun listBySubject(auth: AuthenticatedContext, subjectId: Long): List<ChapterDto>
    suspend fun findById(auth: AuthenticatedContext, chapterId: Long): ChapterDto?
    suspend fun create(auth: AuthenticatedContext, request: CreateChapterRequest): ChapterDto
    suspend fun update(auth: AuthenticatedContext, chapterId: Long, request: UpdateChapterRequest): ChapterDto?
    suspend fun delete(auth: AuthenticatedContext, chapterId: Long): Boolean
}
