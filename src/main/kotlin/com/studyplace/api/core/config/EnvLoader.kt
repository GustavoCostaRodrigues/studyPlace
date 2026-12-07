package com.studyplace.api.core.config

import java.io.File

/**
 * Carrega variaveis de ambiente priorizando variaveis do sistema operacional
 * e fazendo fallback para o arquivo local `.env` (nunca versionado no Git).
 */
object EnvLoader {
    fun load(): Map<String, String> {
        val fileValues = findEnvFile()?.let(::parseEnvFile).orEmpty()
        val merged = LinkedHashMap<String, String>()
        merged.putAll(fileValues)
        System.getenv().forEach { (key, value) ->
            if (value.isNotBlank()) {
                merged[key] = value
            }
        }
        return merged
    }

    private fun findEnvFile(): File? {
        val candidates = listOf(
            File(".env"),
            File("api/.env"),
        )
        return candidates.firstOrNull { it.exists() && it.isFile }
    }

    private fun parseEnvFile(file: File): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        file.readLines(Charsets.UTF_8).forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach

            val separatorIndex = line.indexOf('=')
            if (separatorIndex <= 0) return@forEach

            val key = line.substring(0, separatorIndex).trim()
            var value = line.substring(separatorIndex + 1).trim()
            if (
                (value.startsWith("\"") && value.endsWith("\"") && value.length >= 2) ||
                (value.startsWith("'") && value.endsWith("'") && value.length >= 2)
            ) {
                value = value.substring(1, value.length - 1)
            }
            if (key.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }
}
