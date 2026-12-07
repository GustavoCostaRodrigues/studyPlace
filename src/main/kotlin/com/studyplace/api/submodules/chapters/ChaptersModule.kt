package com.studyplace.api.submodules.chapters

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.submodules.chapters.controllers.ChapterController
import com.studyplace.api.submodules.chapters.repositories.ChapterRepository
import com.studyplace.api.submodules.chapters.routes.chapterRoutes
import com.studyplace.api.submodules.chapters.services.ChapterService
import io.ktor.server.routing.Route

class ChaptersModule(
    private val controller: ChapterController,
) {
    fun registerRoutes(apiV1Route: Route) {
        apiV1Route.chapterRoutes(controller)
    }

    companion object {
        fun create(
            authResolver: AuthContextResolver,
            chapterRepository: ChapterRepository,
        ): ChaptersModule {
            val service = ChapterService(chapterRepository)
            val controller = ChapterController(authResolver, service)
            return ChaptersModule(controller)
        }
    }
}
