package com.studyplace.api.submodules.lessons.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.submodules.lessons.schemas.CreateLessonRequest
import com.studyplace.api.submodules.lessons.schemas.LessonBlockDto
import com.studyplace.api.submodules.lessons.schemas.LessonBlockInput
import com.studyplace.api.submodules.lessons.schemas.LessonSummaryDto
import com.studyplace.api.submodules.lessons.schemas.UpdateLessonRequest

interface LessonRepository {
    suspend fun listBySubject(auth: AuthenticatedContext, subjectId: Long): List<LessonSummaryDto>
    suspend fun findById(auth: AuthenticatedContext, lessonId: Long): LessonSummaryDto?
    suspend fun create(auth: AuthenticatedContext, request: CreateLessonRequest): LessonSummaryDto
    suspend fun update(auth: AuthenticatedContext, lessonId: Long, request: UpdateLessonRequest): LessonSummaryDto?
    suspend fun delete(auth: AuthenticatedContext, lessonId: Long): Boolean
    suspend fun listBlocks(auth: AuthenticatedContext, lessonId: Long): List<LessonBlockDto>
    suspend fun replaceBlocks(auth: AuthenticatedContext, lessonId: Long, blocks: List<LessonBlockInput>): List<LessonBlockDto>
}
