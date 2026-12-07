package com.studyplace.api.submodules.subjects.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.submodules.subjects.schemas.CreateSubjectRequest
import com.studyplace.api.submodules.subjects.schemas.SubjectDto
import com.studyplace.api.submodules.subjects.schemas.UpdateSubjectRequest

interface SubjectRepository {
    suspend fun list(auth: AuthenticatedContext): List<SubjectDto>
    suspend fun findById(auth: AuthenticatedContext, subjectId: Long): SubjectDto?
    suspend fun create(auth: AuthenticatedContext, request: CreateSubjectRequest): SubjectDto
    suspend fun update(auth: AuthenticatedContext, subjectId: Long, request: UpdateSubjectRequest): SubjectDto?
    suspend fun delete(auth: AuthenticatedContext, subjectId: Long): Boolean
}
