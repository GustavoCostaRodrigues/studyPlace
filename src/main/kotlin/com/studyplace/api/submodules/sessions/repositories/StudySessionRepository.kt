package com.studyplace.api.submodules.sessions.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.submodules.sessions.schemas.CreateStudySessionRequest
import com.studyplace.api.submodules.sessions.schemas.StudySessionDto

interface StudySessionRepository {
    suspend fun listRecent(auth: AuthenticatedContext, limit: Int = 200): List<StudySessionDto>
    suspend fun create(auth: AuthenticatedContext, request: CreateStudySessionRequest): StudySessionDto
}
