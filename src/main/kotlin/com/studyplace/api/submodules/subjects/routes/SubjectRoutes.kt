package com.studyplace.api.submodules.subjects.routes

import com.studyplace.api.submodules.subjects.controllers.SubjectController
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.subjectRoutes(controller: SubjectController) {
    route("/subjects") {
        get { controller.list(call) }
        post { controller.create(call) }
        get("/{id}/tree") { controller.getTree(call) }
        patch("/{id}") { controller.update(call) }
        delete("/{id}") { controller.delete(call) }
    }
}
