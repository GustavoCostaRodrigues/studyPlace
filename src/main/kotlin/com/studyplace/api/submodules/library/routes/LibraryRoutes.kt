package com.studyplace.api.submodules.library.routes

import com.studyplace.api.submodules.library.controllers.LibraryAnnotationController
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.libraryRoutes(controller: LibraryAnnotationController) {
    route("/library") {
        route("/annotations") {
            get {
                controller.listByBook(call)
            }
            put {
                controller.upsertPage(call)
            }
        }
    }
}
