package com.studyplace.api.submodules.library

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.submodules.library.controllers.LibraryAnnotationController
import com.studyplace.api.submodules.library.repositories.LibraryAnnotationRepository
import com.studyplace.api.submodules.library.routes.libraryRoutes
import com.studyplace.api.submodules.library.services.LibraryAnnotationService
import io.ktor.server.routing.Route

class LibraryModule private constructor(
    private val controller: LibraryAnnotationController,
) {
    fun registerRoutes(route: Route) {
        route.libraryRoutes(controller)
    }

    companion object {
        fun create(
            authResolver: AuthContextResolver,
            repository: LibraryAnnotationRepository,
        ): LibraryModule {
            val service = LibraryAnnotationService(repository)
            val controller = LibraryAnnotationController(authResolver, service)
            return LibraryModule(controller)
        }
    }
}
