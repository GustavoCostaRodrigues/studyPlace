package com.studyplace.api.submodules.sessions

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.submodules.sessions.controllers.StudySessionController
import com.studyplace.api.submodules.sessions.repositories.StudySessionRepository
import com.studyplace.api.submodules.sessions.routes.sessionRoutes
import com.studyplace.api.submodules.sessions.services.StudySessionService
import io.ktor.server.routing.Route

class SessionsModule private constructor(
    private val controller: StudySessionController,
) {
    fun registerRoutes(route: Route) {
        route.sessionRoutes(controller)
    }

    companion object {
        fun create(
            authResolver: AuthContextResolver,
            repository: StudySessionRepository,
        ): SessionsModule {
            val service = StudySessionService(repository)
            val controller = StudySessionController(authResolver, service)
            return SessionsModule(controller)
        }
    }
}
