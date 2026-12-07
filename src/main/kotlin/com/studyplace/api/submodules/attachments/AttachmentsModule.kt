package com.studyplace.api.submodules.attachments

import com.studyplace.api.core.auth.AuthContextResolver
import com.studyplace.api.submodules.attachments.controllers.AttachmentController
import com.studyplace.api.submodules.attachments.repositories.AttachmentRepository
import com.studyplace.api.submodules.attachments.routes.attachmentRoutes
import com.studyplace.api.submodules.attachments.services.AttachmentService
import io.ktor.server.routing.Route

class AttachmentsModule(
    private val controller: AttachmentController,
) {
    fun registerRoutes(apiV1Route: Route) {
        apiV1Route.attachmentRoutes(controller)
    }

    companion object {
        fun create(
            authResolver: AuthContextResolver,
            attachmentRepository: AttachmentRepository,
        ): AttachmentsModule {
            val service = AttachmentService(attachmentRepository)
            val controller = AttachmentController(authResolver, service)
            return AttachmentsModule(controller)
        }
    }
}
