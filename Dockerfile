# =============================================================================
# StudyPlace API (Ktor / Kotlin JVM 21) — Dockerfile pronto para Vercel Container Runtime
# Tambem compativel com qualquer plataforma Docker (sobrescrevendo PORT).
# =============================================================================

FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

# Copia primeiro os arquivos do Gradle para aproveitar cache de camadas
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew

# Copia o codigo-fonte e gera a distribuicao otimizada
COPY src ./src
RUN ./gradlew installDist --no-daemon

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

COPY --from=build /app/build/install/studyplace-api ./

# A Vercel Container Runtime espera porta 80 por padrao (e sobrescreve PORT se configurado).
ENV APP_ENV=production \
    SERVER_HOST=0.0.0.0 \
    PORT=80 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC"

EXPOSE 80

ENTRYPOINT ["./bin/studyplace-api"]
