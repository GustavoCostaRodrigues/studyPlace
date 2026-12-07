package com.studyplace.api.submodules.chapters.schemas

import kotlinx.serialization.Serializable

@Serializable
data class CreateChapterRequest(
    val subjectId: Long,
    val title: String,
    val description: String? = null,
    val position: Int? = null,
)

@Serializable
data class UpdateChapterRequest(
    val title: String? = null,
    val description: String? = null,
    val position: Int? = null,
)

@Serializable
data class ChapterDto(
    val id: Long,
    val subjectId: Long,
    val title: String,
    val description: String? = null,
    val position: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
