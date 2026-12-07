package com.studyplace.api.submodules.auth

import com.studyplace.api.core.config.AppConfig
import com.studyplace.api.submodules.auth.controllers.AuthController
import com.studyplace.api.submodules.auth.repositories.AuthRepository
import com.studyplace.api.submodules.auth.repositories.SupabaseAuthRepository
import com.studyplace.api.submodules.auth.routes.authRoutes
import com.studyplace.api.submodules.auth.services.AuthService
import io.ktor.client.HttpClient
import io.ktor.server.routing.Route

class AuthModule(
    private val controller: AuthController,
) {
    fun registerRoutes(apiV1Route: Route) {
        apiV1Route.authRoutes(controller)
    }

    companion object {
        fun create(
            config: AppConfig,
            httpClient: HttpClient,
            repositoryOverride: AuthRepository? = null,
        ): AuthModule {
            val repository = repositoryOverride ?: SupabaseAuthRepository(
                httpClient = httpClient,
                config = config.supabase,
            )
            val service = AuthService(repository)
            val controller = AuthController(service)
            return AuthModule(controller)
        }
    }
}
