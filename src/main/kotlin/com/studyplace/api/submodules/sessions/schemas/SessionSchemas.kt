package com.studyplace.api.submodules.sessions.schemas

import kotlinx.serialization.Serializable

@Serializable
data class CreateStudySessionRequest(
    val subjectId: Long? = null,
    val durationMinutes: Int,
    val notes: String? = null,
)

@Serializable
data class StudySessionDto(
    val id: Long,
    val subjectId: Long? = null,
    val durationMinutes: Int,
    val notes: String? = null,
    val studiedAt: String? = null,
)

@Serializable
data class StudySessionSummaryResponse(
    val totalMinutes: Int = 0,
    val weekMinutes: Int = 0,
    val todayMinutes: Int = 0,
    val sessionsCount: Int = 0,
    val recentSessions: List<StudySessionDto> = emptyList(),
)
