package com.studyplace.api.submodules.library.schemas

import kotlinx.serialization.Serializable

@Serializable
data class LibraryPageAnnotationDto(
    val bookId: String,
    val pageIndex: Int,
    val strokesJson: String,
    val updatedAt: String? = null,
)

@Serializable
data class UpsertLibraryPageAnnotationRequest(
    val bookId: String,
    val pageIndex: Int,
    val strokesJson: String,
)
