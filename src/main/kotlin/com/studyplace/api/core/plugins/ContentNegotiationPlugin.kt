package com.studyplace.api.core.plugins

import com.studyplace.api.core.http.SupabaseHttpClientFactory
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation

fun Application.configureSerialization() {
    install(ContentNegotiation) {
        json(SupabaseHttpClientFactory.sharedJson)
    }
}
