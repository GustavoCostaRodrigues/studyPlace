package com.studyplace.api.submodules.agenda.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.submodules.agenda.schemas.AgendaEventDto
import com.studyplace.api.submodules.agenda.schemas.CreateAgendaEventRequest
import com.studyplace.api.submodules.agenda.schemas.UpdateAgendaEventRequest

interface AgendaEventRepository {
    suspend fun list(auth: AuthenticatedContext): List<AgendaEventDto>
    suspend fun create(auth: AuthenticatedContext, request: CreateAgendaEventRequest): AgendaEventDto
    suspend fun update(auth: AuthenticatedContext, eventId: Long, request: UpdateAgendaEventRequest): AgendaEventDto?
    suspend fun delete(auth: AuthenticatedContext, eventId: Long): Boolean
}
