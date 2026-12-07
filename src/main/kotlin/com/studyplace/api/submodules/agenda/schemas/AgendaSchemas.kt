package com.studyplace.api.submodules.agenda.schemas

import kotlinx.serialization.Serializable

@Serializable
data class AgendaEventDto(
    val id: Long,
    val subjectId: Long? = null,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val category: String = "OTHER",
    val startsAt: String,
    val endsAt: String? = null,
    val allDay: Boolean = false,
    val isImportant: Boolean = false,
    val isCompleted: Boolean = false,
    val reminderMinutesBefore: List<Int> = listOf(30),
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class CreateAgendaEventRequest(
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val category: String = "OTHER",
    val subjectId: Long? = null,
    val startsAt: String,
    val endsAt: String? = null,
    val allDay: Boolean = false,
    val isImportant: Boolean = false,
    val reminderMinutesBefore: List<Int> = listOf(30),
)

@Serializable
data class UpdateAgendaEventRequest(
    val title: String? = null,
    val description: String? = null,
    val location: String? = null,
    val category: String? = null,
    val subjectId: Long? = null,
    val clearSubjectId: Boolean = false,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val clearEndsAt: Boolean = false,
    val allDay: Boolean? = null,
    val isImportant: Boolean? = null,
    val isCompleted: Boolean? = null,
    val reminderMinutesBefore: List<Int>? = null,
)
