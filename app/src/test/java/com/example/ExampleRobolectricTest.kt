package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.OfflineTutorEngine
import com.example.data.AppDatabase
import com.example.data.FianaranaRepository
import com.example.data.StudyDayEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name is Fianarana`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Fianarana", appName)
    }

    @Test
    fun `database seeds merged Fianarana and Carnet data offline`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = FianaranaRepository(db.fianaranaDao())
        repo.ensureSeeded()

        val notes = repo.notes.first()
        val decks = repo.decksWithCards.first()
        val slots = repo.slots.first()
        val agenda = repo.agendaItems.first()
        val alarms = repo.alarms.first()

        assertEquals(3, notes.size)
        assertEquals(1, decks.size)
        assertEquals(4, decks.first().cards.size)
        assertTrue(slots.isNotEmpty())
        assertTrue(agenda.isNotEmpty())
        assertTrue(alarms.isNotEmpty())
        db.close()
    }

    @Test
    fun `offline tutor answers curriculum and note questions`() {
        val answer = OfflineTutorEngine.answerOffline(
            query = "Explique moi le théorème de Pythagore",
            allNotes = emptyList(),
            selectedNote = null,
        )
        assertTrue(answer.text.contains("hypoténuse", ignoreCase = true))

        val quiz = OfflineTutorEngine.generateQuizOffline("photosynthèse", 3)
        assertTrue(quiz.isNotEmpty())

        val cards = OfflineTutorEngine.generateFlashcardsOffline("indépendance de Madagascar 1960", emptyList(), 3)
        assertTrue(cards.isNotEmpty())
    }

    @Test
    fun `streak counts consecutive study days`() {
        val today = LocalDate.now()
        val days = listOf(
            StudyDayEntity(today.toString()),
            StudyDayEntity(today.minusDays(1).toString()),
            StudyDayEntity(today.minusDays(2).toString()),
        )
        assertEquals(3, FianaranaRepository.computeStreak(days))
    }

    @Test
    fun `chat history sanitizer keeps strict user-model alternation ending with model`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = com.example.ai.GeminiTutorRepository(com.example.ai.NetworkMonitor(context))
        val raw = listOf(
            com.example.data.ChatMessageEntity("1", "model", "Bonjour", false, 1L),
            com.example.data.ChatMessageEntity("2", "user", "Q1", false, 2L),
            com.example.data.ChatMessageEntity("3", "user", "Q2 after failure", false, 3L),
            com.example.data.ChatMessageEntity("4", "model", "R2", false, 4L),
            com.example.data.ChatMessageEntity("5", "user", "Q3 trailing", false, 5L),
        )
        val sanitized = repo.buildValidChatHistory(raw)
        assertEquals(2, sanitized.size)
        assertEquals("user", sanitized[0].role)
        assertEquals("model", sanitized[1].role)
    }

    @Test
    fun `network error detector recognizes socket and ktor timeout exceptions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = com.example.ai.GeminiTutorRepository(com.example.ai.NetworkMonitor(context))
        assertTrue(repo.isLikelyNetworkError(java.net.SocketTimeoutException("read timed out")))
        assertTrue(repo.isLikelyNetworkError(RuntimeException("wrapper", IllegalStateException("Request timeout has expired"))))
    }

    @Test
    fun `firestore models strip null optional fields and round-trip quiz questions`() {
        val note = com.example.data.NoteEntity(
            id = "n1",
            title = "Pythagore",
            subjectName = "Maths",
            body = "BC2 = AB2 + AC2",
            createdAt = 123456L,
            isExample = true,
            cachedSummary = null,
            cachedSimpleExplanation = null,
        )
        val map = com.example.firebase.FirestoreNote.toCreateMap("user_1", note)
        assertTrue(!map.containsKey("id"))
        assertTrue(!map.containsKey("cachedSummary"))
        assertTrue(!map.containsKey("cachedSimpleExplanation"))
        assertEquals(true, map["exampleNote"])

        val docId = com.example.firebase.FirestoreSlotCompletion.docIdForKey("slot1@2026-11-28")
        assertTrue(docId.matches(Regex("^[a-zA-Z0-9_\\-]+$")))

        val questionsJson = """[{"question":"2+2?","options":["3","4"],"answerIndex":1,"explanation":"Addition"}]"""
        val quiz = com.example.data.QuizResultEntity("q1", "Maths", 1, 1, 999L, questionsJson)
        val quizMap = com.example.firebase.FirestoreQuizResult.toCreateMap("user_1", quiz)
        @Suppress("UNCHECKED_CAST")
        val qList = quizMap["questions"] as List<Map<String, Any>>
        assertEquals(1, qList.size)
        val restored = com.example.firebase.FirestoreQuizResult(
            id = "q1",
            userId = "user_1",
            title = "Maths",
            score = 1,
            total = 1,
            dateMillis = 999L,
            questions = qList,
        ).toEntity()
        assertTrue(restored.questionsJson.contains("Addition"))
    }
}

