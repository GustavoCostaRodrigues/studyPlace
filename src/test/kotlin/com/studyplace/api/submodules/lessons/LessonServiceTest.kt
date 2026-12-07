package com.studyplace.api.submodules.lessons

import com.studyplace.api.core.auth.AuthenticatedContext
import com.studyplace.api.core.errors.ValidationException
import com.studyplace.api.submodules.attachments.repositories.AttachmentRepository
import com.studyplace.api.submodules.attachments.repositories.AttachmentUploadCommand
import com.studyplace.api.submodules.attachments.schemas.AttachmentDto
import com.studyplace.api.submodules.lessons.repositories.LessonRepository
import com.studyplace.api.submodules.lessons.schemas.CreateLessonRequest
import com.studyplace.api.submodules.lessons.schemas.LessonBlockDto
import com.studyplace.api.submodules.lessons.schemas.LessonBlockInput
import com.studyplace.api.submodules.lessons.schemas.LessonSummaryDto
import com.studyplace.api.submodules.lessons.schemas.SaveLessonBlocksRequest
import com.studyplace.api.submodules.lessons.schemas.UpdateLessonRequest
import com.studyplace.api.submodules.lessons.services.LessonService
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class LessonServiceTest {

    private val auth = AuthenticatedContext(
        accessToken = "token",
        authUserId = "00000000-0000-0000-0000-000000000001",
        profileId = 1L,
    )

    private class FakeLessonRepository : LessonRepository {
        var lesson = LessonSummaryDto(id = 10L, subjectId = 1L, chapterId = null, title = "Aula 1")
        var storedBlocks: List<LessonBlockDto> = emptyList()

        override suspend fun listBySubject(auth: AuthenticatedContext, subjectId: Long) = listOf(lesson)
        override suspend fun findById(auth: AuthenticatedContext, lessonId: Long) = if (lessonId == lesson.id) lesson else null
        override suspend fun create(auth: AuthenticatedContext, request: CreateLessonRequest): LessonSummaryDto {
            lesson = LessonSummaryDto(id = 10L, subjectId = request.subjectId, chapterId = request.chapterId, title = request.title)
            return lesson
        }
        override suspend fun update(auth: AuthenticatedContext, lessonId: Long, request: UpdateLessonRequest) = lesson
        override suspend fun delete(auth: AuthenticatedContext, lessonId: Long) = true
        override suspend fun listBlocks(auth: AuthenticatedContext, lessonId: Long) = storedBlocks
        override suspend fun replaceBlocks(
            auth: AuthenticatedContext,
            lessonId: Long,
            blocks: List<LessonBlockInput>,
        ): List<LessonBlockDto> {
            storedBlocks = blocks.mapIndexed { idx, input ->
                LessonBlockDto(
                    id = idx + 1L,
                    lessonId = lessonId,
                    blockType = input.blockType,
                    position = input.position,
                    textContent = input.textContent,
                    isChecked = input.isChecked,
                    attachmentId = input.attachmentId,
                )
            }
            return storedBlocks
        }
    }

    private class FakeAttachmentRepository : AttachmentRepository {
        override suspend fun listBySubject(auth: AuthenticatedContext, subjectId: Long) = emptyList<AttachmentDto>()
        override suspend fun listByLesson(auth: AuthenticatedContext, lessonId: Long) = emptyList<AttachmentDto>()
        override suspend fun findById(auth: AuthenticatedContext, attachmentId: Long) = null
        override suspend fun upload(auth: AuthenticatedContext, command: AttachmentUploadCommand): AttachmentDto =
            error("Not needed in unit test")
        override suspend fun createSignedUrl(auth: AuthenticatedContext, attachmentId: Long, expiresInSeconds: Int) = null
        override suspend fun delete(auth: AuthenticatedContext, attachmentId: Long) = true
    }

    @Test
    fun `create allows loose lesson without chapter and initializes first text block`() = runTest {
        val service = LessonService(FakeLessonRepository(), FakeAttachmentRepository())

        val detail = service.create(
            auth = auth,
            request = CreateLessonRequest(
                subjectId = 1L,
                chapterId = null,
                title = "  Introducao a Algoritmos  ",
            ),
        )

        assertEquals("Introducao a Algoritmos", detail.lesson.title)
        assertNull(detail.lesson.chapterId)
        assertEquals(1, detail.blocks.size)
        assertEquals("text", detail.blocks.first().blockType)
    }

    @Test
    fun `saveBlocks rejects unsupported block type`() = runTest {
        val service = LessonService(FakeLessonRepository(), FakeAttachmentRepository())

        assertFailsWith<ValidationException> {
            service.saveBlocks(
                auth = auth,
                lessonId = 10L,
                request = SaveLessonBlocksRequest(
                    blocks = listOf(LessonBlockInput(blockType = "video_invalido", textContent = "teste")),
                ),
            )
        }
    }

    @Test
    fun `saveBlocks normalizes positions and accepts all supported block types`() = runTest {
        val service = LessonService(FakeLessonRepository(), FakeAttachmentRepository())

        val result = service.saveBlocks(
            auth = auth,
            lessonId = 10L,
            request = SaveLessonBlocksRequest(
                blocks = listOf(
                    LessonBlockInput(blockType = "heading", position = 9, textContent = "Resumo"),
                    LessonBlockInput(blockType = "text", position = 3, textContent = "Notas da aula"),
                    LessonBlockInput(blockType = "checklist", position = 7, textContent = "Revisar exercicios", isChecked = true),
                    LessonBlockInput(blockType = "image", position = 8, textContent = "Quadro branco"),
                    LessonBlockInput(blockType = "audio", position = 10, textContent = "Explicacao do professor"),
                ),
            ),
        )

        assertEquals(5, result.blocks.size)
        assertEquals(listOf(0, 1, 2, 3, 4), result.blocks.map { it.position })
    }
}
