package com.studyplace.api.submodules.attachments.routes

import com.studyplace.api.submodules.attachments.controllers.AttachmentController
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.attachmentRoutes(controller: AttachmentController) {
    route("/attachments") {
        post { controller.upload(call) }
        get("/{id}/url") { controller.getSignedUrl(call) }
        delete("/{id}") { controller.delete(call) }
    }
}
