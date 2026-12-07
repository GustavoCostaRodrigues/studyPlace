package com.studyplace.api.submodules.lessons.schemas

import com.studyplace.api.submodules.attachments.schemas.AttachmentDto
import kotlinx.serialization.Serializable

@Serializable
data class CreateLessonRequest(
    val subjectId: Long,
    val chapterId: Long? = null,
    val title: String,
    val position: Int? = null,
)

@Serializable
data class UpdateLessonRequest(
    val title: String? = null,
    val chapterId: Long? = null,
    val moveToRoot: Boolean = false,
    val position: Int? = null,
    val isFavorite: Boolean? = null,
)

@Serializable
data class LessonSummaryDto(
    val id: Long,
    val subjectId: Long,
    val chapterId: Long? = null,
    val title: String,
    val position: Int = 0,
    val isFavorite: Boolean = false,
    val hasImage: Boolean = false,
    val hasAudio: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class LessonBlockDto(
    val id: Long? = null,
    val lessonId: Long? = null,
    val blockType: String, // "heading" | "text" | "checklist" | "image" | "audio" | "file"
    val position: Int = 0,
    val textContent: String = "",
    val isChecked: Boolean = false,
    val attachmentId: Long? = null,
    val attachment: AttachmentDto? = null,
)

@Serializable
data class SaveLessonBlocksRequest(
    val blocks: List<LessonBlockInput>,
)

@Serializable
data class LessonBlockInput(
    val blockType: String,
    val position: Int = 0,
    val textContent: String = "",
    val isChecked: Boolean = false,
    val attachmentId: Long? = null,
)

@Serializable
data class LessonDetailResponse(
    val lesson: LessonSummaryDto,
    val blocks: List<LessonBlockDto> = emptyList(),
    val attachments: List<AttachmentDto> = emptyList(),
)
