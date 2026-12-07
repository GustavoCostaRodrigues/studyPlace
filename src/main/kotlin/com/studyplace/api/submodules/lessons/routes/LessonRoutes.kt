package com.studyplace.api.submodules.lessons.routes

import com.studyplace.api.submodules.lessons.controllers.LessonController
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.lessonRoutes(controller: LessonController) {
    route("/lessons") {
        post { controller.create(call) }
        get("/{id}") { controller.getDetail(call) }
        patch("/{id}") { controller.update(call) }
        put("/{id}/blocks") { controller.saveBlocks(call) }
        delete("/{id}") { controller.delete(call) }
    }
}
