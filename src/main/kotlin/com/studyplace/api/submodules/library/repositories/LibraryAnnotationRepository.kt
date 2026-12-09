package com.studyplace.api.submodules.library.repositories

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.submodules.library.schemas.LibraryPageAnnotationDto
import com.studyplace.api.submodules.library.schemas.UpsertLibraryPageAnnotationRequest

interface LibraryAnnotationRepository {
    suspend fun listByBook(auth: AuthenticatedContext, bookId: String): List<LibraryPageAnnotationDto>
    suspend fun upsertPage(
        auth: AuthenticatedContext,
        request: UpsertLibraryPageAnnotationRequest,
    ): LibraryPageAnnotationDto
}
