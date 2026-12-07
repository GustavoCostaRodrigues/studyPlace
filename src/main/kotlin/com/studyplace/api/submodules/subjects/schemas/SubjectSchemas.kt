package com.studyplace.api.submodules.subjects.schemas

import com.studyplace.api.submodules.attachments.schemas.AttachmentDto
import com.studyplace.api.submodules.chapters.schemas.ChapterDto
import com.studyplace.api.submodules.lessons.schemas.LessonSummaryDto
import kotlinx.serialization.Serializable

@Serializable
data class CreateSubjectRequest(
    val title: String,
    val description: String? = null,
    val colorHex: String = "#013758",
    val icon: String = "book",
)

@Serializable
data class UpdateSubjectRequest(
    val title: String? = null,
    val description: String? = null,
    val colorHex: String? = null,
    val icon: String? = null,
    val position: Int? = null,
)

@Serializable
data class SubjectDto(
    val id: Long,
    val title: String,
    val description: String? = null,
    val colorHex: String = "#013758",
    val icon: String = "book",
    val position: Int = 0,
    val chaptersCount: Int = 0,
    val lessonsCount: Int = 0,
    val attachmentsCount: Int = 0,
    val studyMinutes: Int = 0,
    val hasFavorite: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class ChapterTreeDto(
    val chapter: ChapterDto,
    val lessons: List<LessonSummaryDto> = emptyList(),
    val attachments: List<AttachmentDto> = emptyList(),
)

@Serializable
data class SubjectTreeResponse(
    val subject: SubjectDto,
    val chapters: List<ChapterTreeDto> = emptyList(),
    val looseLessons: List<LessonSummaryDto> = emptyList(),
    val allAttachments: List<AttachmentDto> = emptyList(),
)
