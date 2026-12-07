package com.studyplace.api.submodules.subjects

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.submodules.attachments.repositories.AttachmentRepository
import com.studyplace.api.submodules.chapters.repositories.ChapterRepository
import com.studyplace.api.submodules.lessons.repositories.LessonRepository
import com.studyplace.api.submodules.subjects.controllers.SubjectController
import com.studyplace.api.submodules.subjects.repositories.SubjectRepository
import com.studyplace.api.submodules.subjects.routes.subjectRoutes
import com.studyplace.api.submodules.subjects.services.SubjectService
import io.ktor.server.routing.Route

class SubjectsModule(
    private val controller: SubjectController,
) {
    fun registerRoutes(apiV1Route: Route) {
        apiV1Route.subjectRoutes(controller)
    }

    companion object {
        fun create(
            authResolver: AuthContextResolver,
            subjectRepository: SubjectRepository,
            chapterRepository: ChapterRepository,
            lessonRepository: LessonRepository,
            attachmentRepository: AttachmentRepository,
        ): SubjectsModule {
            val service = SubjectService(
                subjectRepository = subjectRepository,
                chapterRepository = chapterRepository,
                lessonRepository = lessonRepository,
                attachmentRepository = attachmentRepository,
            )
            val controller = SubjectController(authResolver, service)
            return SubjectsModule(controller)
        }
    }
}
