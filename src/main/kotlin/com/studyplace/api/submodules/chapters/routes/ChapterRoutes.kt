package com.studyplace.api.submodules.chapters.routes

import com.studyplace.api.submodules.chapters.controllers.ChapterController
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.chapterRoutes(controller: ChapterController) {
    route("/chapters") {
        post { controller.create(call) }
        patch("/{id}") { controller.update(call) }
        delete("/{id}") { controller.delete(call) }
    }
}
