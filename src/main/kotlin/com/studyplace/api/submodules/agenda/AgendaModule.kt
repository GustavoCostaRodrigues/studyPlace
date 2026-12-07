package com.studyplace.api.submodules.agenda

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.submodules.agenda.controllers.AgendaController
import com.studyplace.api.submodules.agenda.repositories.AgendaEventRepository
import com.studyplace.api.submodules.agenda.routes.agendaRoutes
import com.studyplace.api.submodules.agenda.services.AgendaService
import io.ktor.server.routing.Route

class AgendaModule private constructor(
    private val controller: AgendaController,
) {
    fun registerRoutes(route: Route) {
        route.agendaRoutes(controller)
    }

    companion object {
        fun create(
            authResolver: AuthContextResolver,
            repository: AgendaEventRepository,
        ): AgendaModule {
            val service = AgendaService(repository)
            val controller = AgendaController(authResolver, service)
            return AgendaModule(controller)
        }
    }
}
