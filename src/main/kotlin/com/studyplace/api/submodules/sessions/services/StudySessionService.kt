package com.studyplace.api.submodules.sessions.services

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.sessions.repositories.StudySessionRepository
import com.studyplace.api.submodules.sessions.schemas.CreateStudySessionRequest
import com.studyplace.api.submodules.sessions.schemas.StudySessionDto
import com.studyplace.api.submodules.sessions.schemas.StudySessionSummaryResponse
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

class StudySessionService(
    private val repository: StudySessionRepository,
) {
    suspend fun getSummary(auth: AuthenticatedContext): StudySessionSummaryResponse {
        val sessions = repository.listRecent(auth, limit = 500)
        val nowUtc = Instant.now()
        val weekCutoff = nowUtc.minusSeconds(7L * 24L * 3600L)
        val todayUtc = LocalDate.now(ZoneOffset.UTC)

        var totalMinutes = 0
        var weekMinutes = 0
        var todayMinutes = 0

        sessions.forEach { session ->
            totalMinutes += session.durationMinutes
            val studiedInstant = parseInstantOrNull(session.studiedAt)
            if (studiedInstant != null) {
                if (!studiedInstant.isBefore(weekCutoff)) {
                    weekMinutes += session.durationMinutes
                }
                if (studiedInstant.atZone(ZoneOffset.UTC).toLocalDate() == todayUtc) {
                    todayMinutes += session.durationMinutes
                }
            }
        }

        return StudySessionSummaryResponse(
            totalMinutes = totalMinutes,
            weekMinutes = weekMinutes,
            todayMinutes = todayMinutes,
            sessionsCount = sessions.size,
            recentSessions = sessions.take(15),
        )
    }

    suspend fun create(auth: AuthenticatedContext, request: CreateStudySessionRequest): StudySessionDto {
        if (request.durationMinutes !in 1..1440) {
            throw ValidationException(
                message = "A duracao da sessao deve ficar entre 1 e 1440 minutos.",
                fieldErrors = mapOf("durationMinutes" to "Informe um valor entre 1 e 1440 minutos."),
            )
        }
        return repository.create(auth, request)
    }

    private fun parseInstantOrNull(iso: String?): Instant? {
        if (iso.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(iso).toInstant() }
            .recoverCatching { Instant.parse(iso) }
            .getOrNull()
    }
}
