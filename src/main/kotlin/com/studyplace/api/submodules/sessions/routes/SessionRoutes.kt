package com.studyplace.api.submodules.sessions.routes

import com.studyplace.api.submodules.sessions.controllers.StudySessionController
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.sessionRoutes(controller: StudySessionController) {
    route("/sessions") {
        get("/summary") { controller.getSummary(call) }
        post { controller.create(call) }
    }
}
