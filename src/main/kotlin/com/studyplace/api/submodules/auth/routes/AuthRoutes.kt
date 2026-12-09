package com.studyplace.api.submodules.auth.routes

import com.studyplace.api.submodules.auth.controllers.AuthController
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.authRoutes(controller: AuthController) {
    route("/auth") {
        post("/register") {
            controller.register(call)
        }

        post("/login") {
            controller.login(call)
        }

        post("/refresh") {
            controller.refresh(call)
        }

        get("/me") {
            controller.me(call)
        }

        post("/avatar") {
            controller.uploadAvatar(call)
        }

        post("/logout") {
            controller.logout(call)
        }
    }
}
