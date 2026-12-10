package com.studyplace.api.submodules.subjects.services

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.errors.NotFoundException
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.attachments.repositories.AttachmentRepository
import com.studyplace.api.submodules.chapters.repositories.ChapterRepository
import com.studyplace.api.submodules.lessons.repositories.LessonRepository
import com.studyplace.api.submodules.subjects.repositories.SubjectRepository
import com.studyplace.api.submodules.subjects.schemas.ChapterTreeDto
import com.studyplace.api.submodules.subjects.schemas.CreateSubjectRequest
import com.studyplace.api.submodules.subjects.schemas.SubjectDto
import com.studyplace.api.submodules.subjects.schemas.SubjectTreeResponse
import com.studyplace.api.submodules.subjects.schemas.UpdateSubjectRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class SubjectService(
    private val subjectRepository: SubjectRepository,
    private val chapterRepository: ChapterRepository,
    private val lessonRepository: LessonRepository,
    private val attachmentRepository: AttachmentRepository,
) {
    suspend fun list(auth: AuthenticatedContext): List<SubjectDto> =
        subjectRepository.list(auth)

    suspend fun getTree(auth: AuthenticatedContext, subjectId: Long): SubjectTreeResponse = coroutineScope {
        val subjectDeferred = async { subjectRepository.findById(auth, subjectId) }
        val chaptersDeferred = async { chapterRepository.listBySubject(auth, subjectId) }
        val rawLessonsDeferred = async { lessonRepository.listBySubject(auth, subjectId) }
        val attachmentsDeferred = async { attachmentRepository.listBySubject(auth, subjectId) }

        val subject = subjectDeferred.await()
            ?: throw NotFoundException("Materia nao encontrada.")
        val chapters = chaptersDeferred.await()
        val rawLessons = rawLessonsDeferred.await()
        val attachments = attachmentsDeferred.await()

        val attachmentsByLesson = attachments
            .filter { it.lessonId != null }
            .groupBy { it.lessonId!! }

        val lessons = rawLessons.map { lesson ->
            val lessonMedia = attachmentsByLesson[lesson.id].orEmpty()
            lesson.copy(
                hasImage = lessonMedia.any { it.mediaType == "image" },
                hasAudio = lessonMedia.any { it.mediaType == "audio" },
            )
        }

        val lessonsByChapter = lessons.filter { it.chapterId != null }.groupBy { it.chapterId }
        val looseLessons = lessons.filter { it.chapterId == null }
        val attachmentsByChapter = attachments
            .filter { it.chapterId != null && it.lessonId == null }
            .groupBy { it.chapterId }

        val chapterTrees = chapters.map { chapter ->
            ChapterTreeDto(
                chapter = chapter,
                lessons = lessonsByChapter[chapter.id].orEmpty(),
                attachments = attachmentsByChapter[chapter.id].orEmpty(),
            )
        }

        SubjectTreeResponse(
            subject = subject.copy(
                chaptersCount = chapters.size,
                lessonsCount = lessons.size,
                attachmentsCount = attachments.size,
                hasFavorite = lessons.any { it.isFavorite },
            ),
            chapters = chapterTrees,
            looseLessons = looseLessons,
            allAttachments = attachments,
        )
    }

    suspend fun create(auth: AuthenticatedContext, request: CreateSubjectRequest): SubjectDto {
        val title = request.title.trim()
        val fieldErrors = LinkedHashMap<String, String>()
        if (title.isEmpty() || title.length > 120) {
            fieldErrors["title"] = "Informe um nome valido para a materia (1 a 120 caracteres)."
        }
        if (!HEX_COLOR_REGEX.matches(request.colorHex)) {
            fieldErrors["colorHex"] = "Cor invalida. Use o formato hexadecimal #RRGGBB."
        }
        if (fieldErrors.isNotEmpty()) {
            throw ValidationException("Revise os dados da materia.", fieldErrors)
        }
        return subjectRepository.create(auth, request.copy(title = title))
    }

    suspend fun update(auth: AuthenticatedContext, subjectId: Long, request: UpdateSubjectRequest): SubjectDto {
        val fieldErrors = LinkedHashMap<String, String>()
        request.title?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > 120) {
                fieldErrors["title"] = "Nome da materia invalido (1 a 120 caracteres)."
            }
        }
        request.colorHex?.let { hex ->
            if (!HEX_COLOR_REGEX.matches(hex)) {
                fieldErrors["colorHex"] = "Cor invalida. Use o formato hexadecimal #RRGGBB."
            }
        }
        if (fieldErrors.isNotEmpty()) {
            throw ValidationException("Revise os dados da materia.", fieldErrors)
        }
        return subjectRepository.update(auth, subjectId, request)
            ?: throw NotFoundException("Materia nao encontrada.")
    }

    suspend fun delete(auth: AuthenticatedContext, subjectId: Long) {
        if (!subjectRepository.delete(auth, subjectId)) {
            throw NotFoundException("Materia nao encontrada.")
        }
    }

    private companion object {
        val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
    }
}
