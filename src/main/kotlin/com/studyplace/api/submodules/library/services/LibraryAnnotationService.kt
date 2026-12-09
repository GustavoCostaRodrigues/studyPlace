package com.studyplace.api.submodules.library.services

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.library.repositories.LibraryAnnotationRepository
import com.studyplace.api.submodules.library.schemas.LibraryPageAnnotationDto
import com.studyplace.api.submodules.library.schemas.UpsertLibraryPageAnnotationRequest

class LibraryAnnotationService(
    private val repository: LibraryAnnotationRepository,
) {
    suspend fun listByBook(auth: AuthenticatedContext, bookId: String): List<LibraryPageAnnotationDto> {
        val cleanBookId = bookId.trim()
        if (cleanBookId.isEmpty() || cleanBookId.length > MAX_BOOK_ID_LENGTH) {
            throw ValidationException("Identificador do livro invalido.")
        }
        return repository.listByBook(auth, cleanBookId)
    }

    suspend fun upsertPage(
        auth: AuthenticatedContext,
        request: UpsertLibraryPageAnnotationRequest,
    ): LibraryPageAnnotationDto {
        val cleanBookId = request.bookId.trim()
        if (cleanBookId.isEmpty() || cleanBookId.length > MAX_BOOK_ID_LENGTH) {
            throw ValidationException("Identificador do livro invalido.")
        }
        if (request.pageIndex < 0) {
            throw ValidationException("Indice de pagina invalido.")
        }
        val cleanJson = request.strokesJson.trim().ifEmpty { "[]" }
        if (cleanJson.length > MAX_STROKES_JSON_LENGTH) {
            throw ValidationException("Muitas anotacoes nesta pagina (limite de 512 KB por pagina).")
        }
        return repository.upsertPage(
            auth = auth,
            request = request.copy(
                bookId = cleanBookId,
                strokesJson = cleanJson,
            ),
        )
    }

    private companion object {
        const val MAX_BOOK_ID_LENGTH = 240
        const val MAX_STROKES_JSON_LENGTH = 512 * 1024
    }
}
