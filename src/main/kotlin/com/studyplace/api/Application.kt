package com.studyplace.api

import com.studyplace.api.core.config.AppConfig
import com.studyplace.api.core.http.SupabaseHttpClientFactory
import com.studyplace.api.core.plugins.configureCors
import com.studyplace.api.core.plugins.configureMonitoring
import com.studyplace.api.core.plugins.configureSerialization
import com.studyplace.api.core.plugins.configureStatusPages
import com.studyplace.api.submodules.auth.repositories.AuthRepository
import com.studyplace.api.submodules.registerModules
import io.ktor.client.HttpClient
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

fun main() {
    val config = AppConfig.fromEnvironment()

    embeddedServer(
        factory = Netty,
        port = config.server.port,
        host = config.server.host,
    ) {
        studyPlaceApi(config = config)
    }.start(wait = true)
}

fun Application.studyPlaceApi(
    config: AppConfig = AppConfig.fromEnvironment(),
    httpClient: HttpClient = SupabaseHttpClientFactory.create(),
    authRepositoryOverride: AuthRepository? = null,
) {
    monitor.subscribe(ApplicationStopped) {
        httpClient.close()
    }

    configureMonitoring()
    configureSerialization()
    configureCors(config.cors)
    configureStatusPages()
    registerModules(
        config = config,
        httpClient = httpClient,
        authRepositoryOverride = authRepositoryOverride,
    )
}
