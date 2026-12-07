package com.studyplace.api.core.config

data class ServerConfig(
    val environment: String,
    val host: String,
    val port: Int,
)

class SupabaseConfig(
    val url: String,
    val anonKey: String,
    val secretKey: String? = null,
) {
    val authBaseUrl: String get() = "${url.trimEnd('/')}/auth/v1"
    val restBaseUrl: String get() = "${url.trimEnd('/')}/rest/v1"
    val storageBaseUrl: String get() = "${url.trimEnd('/')}/storage/v1"

    override fun toString(): String =
        "SupabaseConfig(url=${url.trimEnd('/')}, anonKey=***REDACTED***, secretKey=${if (secretKey.isNullOrBlank()) "unset" else "***REDACTED***"})"
}

data class CorsConfig(
    val allowedHosts: List<String>,
    val isDevelopment: Boolean,
)

data class AppConfig(
    val server: ServerConfig,
    val supabase: SupabaseConfig,
    val cors: CorsConfig,
) {
    companion object {
        fun fromEnvironment(env: Map<String, String> = EnvLoader.load()): AppConfig {
            val environment = env["APP_ENV"]?.trim()?.ifEmpty { "development" } ?: "development"
            val host = env["SERVER_HOST"]?.trim()?.ifEmpty { "0.0.0.0" } ?: "0.0.0.0"
            val port = env["PORT"]?.trim()?.toIntOrNull()
                ?: env["SERVER_PORT"]?.trim()?.toIntOrNull()
                ?: 8080

            val supabaseUrl = env["SUPABASE_URL"]?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: error("Variavel obrigatoria SUPABASE_URL nao configurada em api/.env ou no ambiente.")

            val supabaseAnonKey = env["SUPABASE_ANON_KEY"]?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: error("Variavel obrigatoria SUPABASE_ANON_KEY nao configurada em api/.env ou no ambiente.")

            val supabaseSecretKey = env["SUPABASE_SECRET_KEY"]?.trim()?.takeIf { it.isNotEmpty() }

            val allowedHosts = env["CORS_ALLOWED_HOSTS"]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()

            return AppConfig(
                server = ServerConfig(
                    environment = environment,
                    host = host,
                    port = port,
                ),
                supabase = SupabaseConfig(
                    url = supabaseUrl.trimEnd('/'),
                    anonKey = supabaseAnonKey,
                    secretKey = supabaseSecretKey,
                ),
                cors = CorsConfig(
                    allowedHosts = allowedHosts,
                    isDevelopment = environment.equals("development", ignoreCase = true),
                ),
            )
        }
    }
}
