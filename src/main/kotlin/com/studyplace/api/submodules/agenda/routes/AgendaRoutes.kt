package com.studyplace.api.submodules.agenda.routes

import com.studyplace.api.submodules.agenda.controllers.AgendaController
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.agendaRoutes(controller: AgendaController) {
    route("/agenda") {
        get { controller.list(call) }
        post { controller.create(call) }
        patch("/{id}") { controller.update(call) }
        delete("/{id}") { controller.delete(call) }
    }
}
