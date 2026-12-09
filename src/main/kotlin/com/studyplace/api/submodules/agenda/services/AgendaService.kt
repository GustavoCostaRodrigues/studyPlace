package com.studyplace.api.submodules.agenda.services

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.errors.NotFoundException
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.agenda.repositories.AgendaEventRepository
import com.studyplace.api.submodules.agenda.schemas.AgendaEventDto
import com.studyplace.api.submodules.agenda.schemas.CreateAgendaEventRequest
import com.studyplace.api.submodules.agenda.schemas.UpdateAgendaEventRequest
import java.time.Instant

class AgendaService(
    private val repository: AgendaEventRepository,
) {
    suspend fun list(auth: AuthenticatedContext): List<AgendaEventDto> =
        repository.list(auth)

    suspend fun create(auth: AuthenticatedContext, request: CreateAgendaEventRequest): AgendaEventDto {
        val fieldErrors = LinkedHashMap<String, String>()
        val title = request.title.trim()
        if (title.isEmpty() || title.length > 160) {
            fieldErrors["title"] = "Informe um titulo valido (1 a 160 caracteres)."
        }
        val normalizedCategory = request.category.trim().uppercase()
        if (normalizedCategory !in VALID_CATEGORIES) {
            fieldErrors["category"] = "Categoria invalida."
        }
        val startInstant = parseInstantOrNull(request.startsAt)
        if (startInstant == null) {
            fieldErrors["startsAt"] = "Data/hora de inicio invalida (use ISO-8601)."
        }
        val endInstant = request.endsAt?.takeIf { it.isNotBlank() }?.let { raw ->
            parseInstantOrNull(raw).also { parsed ->
                if (parsed == null) fieldErrors["endsAt"] = "Data/hora de termino invalida."
            }
        }
        if (startInstant != null && endInstant != null && endInstant.isBefore(startInstant)) {
            fieldErrors["endsAt"] = "O horario de termino deve ser igual ou posterior ao inicio."
        }
        val sanitizedReminders = sanitizeReminders(request.reminderMinutesBefore, fieldErrors)

        if (fieldErrors.isNotEmpty()) {
            throw ValidationException("Revise os dados do compromisso.", fieldErrors)
        }

        return repository.create(
            auth = auth,
            request = request.copy(
                title = title,
                category = normalizedCategory,
                startsAt = startInstant!!.toString(),
                endsAt = endInstant?.toString(),
                reminderMinutesBefore = sanitizedReminders,
            ),
        )
    }

    suspend fun update(
        auth: AuthenticatedContext,
        eventId: Long,
        request: UpdateAgendaEventRequest,
    ): AgendaEventDto {
        val fieldErrors = LinkedHashMap<String, String>()
        request.title?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > 160) {
                fieldErrors["title"] = "Informe um titulo valido (1 a 160 caracteres)."
            }
        }
        val normalizedCategory = request.category?.trim()?.uppercase()?.also { cat ->
            if (cat !in VALID_CATEGORIES) {
                fieldErrors["category"] = "Categoria invalida."
            }
        }
        val startInstant = request.startsAt?.let { raw ->
            parseInstantOrNull(raw).also { parsed ->
                if (parsed == null) fieldErrors["startsAt"] = "Data/hora de inicio invalida."
            }
        }
        val endInstant = if (!request.clearEndsAt && !request.endsAt.isNullOrBlank()) {
            parseInstantOrNull(request.endsAt).also { parsed ->
                if (parsed == null) fieldErrors["endsAt"] = "Data/hora de termino invalida."
            }
        } else {
            null
        }
        if (startInstant != null && endInstant != null && endInstant.isBefore(startInstant)) {
            fieldErrors["endsAt"] = "O horario de termino deve ser igual ou posterior ao inicio."
        }
        val sanitizedReminders = request.reminderMinutesBefore?.let { sanitizeReminders(it, fieldErrors) }

        if (fieldErrors.isNotEmpty()) {
            throw ValidationException("Revise os dados do compromisso.", fieldErrors)
        }

        val normalized = request.copy(
            title = request.title?.trim(),
            category = normalizedCategory,
            startsAt = startInstant?.toString(),
            endsAt = if (request.clearEndsAt) null else endInstant?.toString(),
            reminderMinutesBefore = sanitizedReminders,
        )
        return repository.update(auth, eventId, normalized)
            ?: throw NotFoundException("Compromisso nao encontrado.")
    }

    suspend fun delete(auth: AuthenticatedContext, eventId: Long) {
        if (!repository.delete(auth, eventId)) {
            throw NotFoundException("Compromisso nao encontrado.")
        }
    }

    private fun parseInstantOrNull(raw: String): Instant? =
        runCatching { Instant.parse(raw.trim()) }.getOrNull()

    private fun sanitizeReminders(
        raw: List<Int>,
        fieldErrors: MutableMap<String, String>,
    ): List<Int> {
        val invalid = raw.any { it < 0 || it > MAX_REMINDER_MINUTES }
        if (invalid) {
            fieldErrors["reminderMinutesBefore"] = "Lembretes devem estar entre 0 e $MAX_REMINDER_MINUTES minutos."
            return emptyList()
        }
        return raw.distinct().sortedDescending().take(MAX_REMINDERS_PER_EVENT)
    }

    private companion object {
        val VALID_CATEGORIES = setOf("EXAM", "MEETING", "ASSIGNMENT", "REVIEW", "APPOINTMENT", "OTHER")
        const val MAX_REMINDER_MINUTES = 43_200 // 30 dias
        const val MAX_REMINDERS_PER_EVENT = 5
    }
}
