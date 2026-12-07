package com.studyplace.api.core.schemas

import kotlinx.serialization.Serializable

@Serializable
data class ApiResponse<T>(
    val success: Boolean = true,
    val message: String? = null,
    val data: T? = null,
)

@Serializable
data class ApiErrorResponse(
    val success: Boolean = false,
    val code: String,
    val message: String,
    val fieldErrors: Map<String, String> = emptyMap(),
)

@Serializable
data class HealthResponse(
    val status: String,
    val service: String,
    val environment: String,
)
