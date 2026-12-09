package com.studyplace.api.submodules

import com.studyplace.api.core.auth.SupabaseAuthContextResolver
import com.studyplace.api.core.config.AppConfig
import com.studyplace.api.core.schemas.HealthResponse
import com.studyplace.api.submodules.agenda.AgendaModule
import com.studyplace.api.submodules.agenda.repositories.SupabaseAgendaEventRepository
import com.studyplace.api.submodules.attachments.AttachmentsModule
import com.studyplace.api.submodules.attachments.repositories.SupabaseAttachmentRepository
import com.studyplace.api.submodules.auth.AuthModule
import com.studyplace.api.submodules.auth.repositories.AuthRepository
import com.studyplace.api.submodules.chapters.ChaptersModule
import com.studyplace.api.submodules.chapters.repositories.SupabaseChapterRepository
import com.studyplace.api.submodules.lessons.LessonsModule
import com.studyplace.api.submodules.lessons.repositories.SupabaseLessonRepository
import com.studyplace.api.submodules.library.LibraryModule
import com.studyplace.api.submodules.library.repositories.SupabaseLibraryAnnotationRepository
import com.studyplace.api.submodules.sessions.SessionsModule
import com.studyplace.api.submodules.sessions.repositories.SupabaseStudySessionRepository
import com.studyplace.api.submodules.subjects.SubjectsModule
import com.studyplace.api.submodules.subjects.repositories.SupabaseSubjectRepository
import io.ktor.client.HttpClient
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

/**
 * Registro central do monolito modular.
 * Cada modulo de dominio tem sua propria pasta com routes, schemas, controllers, services e repositories.
 */
fun Application.registerModules(
    config: AppConfig,
    httpClient: HttpClient,
    authRepositoryOverride: AuthRepository? = null,
) {
    val authResolver = SupabaseAuthContextResolver(httpClient, config.supabase)
    val subjectRepository = SupabaseSubjectRepository(httpClient, config.supabase)
    val chapterRepository = SupabaseChapterRepository(httpClient, config.supabase)
    val lessonRepository = SupabaseLessonRepository(httpClient, config.supabase)
    val attachmentRepository = SupabaseAttachmentRepository(httpClient, config.supabase)
    val sessionRepository = SupabaseStudySessionRepository(httpClient, config.supabase)
    val agendaRepository = SupabaseAgendaEventRepository(httpClient, config.supabase)
    val libraryAnnotationRepository = SupabaseLibraryAnnotationRepository(httpClient, config.supabase)

    val authModule = AuthModule.create(
        config = config,
        httpClient = httpClient,
        repositoryOverride = authRepositoryOverride,
    )
    val subjectsModule = SubjectsModule.create(
        authResolver = authResolver,
        subjectRepository = subjectRepository,
        chapterRepository = chapterRepository,
        lessonRepository = lessonRepository,
        attachmentRepository = attachmentRepository,
    )
    val chaptersModule = ChaptersModule.create(
        authResolver = authResolver,
        chapterRepository = chapterRepository,
    )
    val lessonsModule = LessonsModule.create(
        authResolver = authResolver,
        lessonRepository = lessonRepository,
        attachmentRepository = attachmentRepository,
    )
    val attachmentsModule = AttachmentsModule.create(
        authResolver = authResolver,
        attachmentRepository = attachmentRepository,
    )
    val sessionsModule = SessionsModule.create(
        authResolver = authResolver,
        repository = sessionRepository,
    )
    val agendaModule = AgendaModule.create(
        authResolver = authResolver,
        repository = agendaRepository,
    )
    val libraryModule = LibraryModule.create(
        authResolver = authResolver,
        repository = libraryAnnotationRepository,
    )

    routing {
        get("/health") {
            call.respond(
                status = HttpStatusCode.OK,
                message = HealthResponse(
                    status = "ok",
                    service = "studyplace-api",
                    environment = config.server.environment,
                ),
            )
        }

        route("/api/v1") {
            authModule.registerRoutes(this)
            subjectsModule.registerRoutes(this)
            chaptersModule.registerRoutes(this)
            lessonsModule.registerRoutes(this)
            attachmentsModule.registerRoutes(this)
            sessionsModule.registerRoutes(this)
            agendaModule.registerRoutes(this)
            libraryModule.registerRoutes(this)
        }
    }
}
