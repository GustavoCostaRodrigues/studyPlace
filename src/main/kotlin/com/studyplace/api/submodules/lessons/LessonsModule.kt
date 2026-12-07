package com.studyplace.api.submodules.lessons

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.submodules.attachments.repositories.AttachmentRepository
import com.studyplace.api.submodules.lessons.controllers.LessonController
import com.studyplace.api.submodules.lessons.repositories.LessonRepository
import com.studyplace.api.submodules.lessons.routes.lessonRoutes
import com.studyplace.api.submodules.lessons.services.LessonService
import io.ktor.server.routing.Route

class LessonsModule(
    private val controller: LessonController,
) {
    fun registerRoutes(apiV1Route: Route) {
        apiV1Route.lessonRoutes(controller)
    }

    companion object {
        fun create(
            authResolver: AuthContextResolver,
            lessonRepository: LessonRepository,
            attachmentRepository: AttachmentRepository,
        ): LessonsModule {
            val service = LessonService(lessonRepository, attachmentRepository)
            val controller = LessonController(authResolver, service)
            return LessonsModule(controller)
        }
    }
}
