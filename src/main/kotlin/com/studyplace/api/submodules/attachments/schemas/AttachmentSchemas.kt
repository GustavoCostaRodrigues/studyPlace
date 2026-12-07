package com.studyplace.api.submodules.attachments.schemas

import kotlinx.serialization.Serializable

@Serializable
data class AttachmentDto(
    val id: Long,
    val subjectId: Long,
    val chapterId: Long? = null,
    val lessonId: Long? = null,
    val mediaType: String, // "image" | "audio" | "document"
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationSeconds: Int? = null,
    val signedUrl: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class AttachmentSignedUrlResponse(
    val id: Long,
    val signedUrl: String,
    val expiresInSeconds: Int,
)
