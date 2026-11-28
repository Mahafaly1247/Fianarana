package com.example.ai

import android.util.Log
import com.example.data.ChatMessageEntity
import com.example.data.NoteEntity
import com.example.data.QuizQuestion
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface StreamChunkResult {
    data class Partial(val text: String, val isOffline: Boolean) : StreamChunkResult
    data class Completed(val text: String, val isOffline: Boolean) : StreamChunkResult
}

data class GeneratedCardsResult(
    val cards: List<Pair<String, String>>,
    val isOffline: Boolean,
)

data class GeneratedQuizResult(
    val questions: List<QuizQuestion>,
    val isOffline: Boolean,
)

class GeminiTutorRepository(private val networkMonitor: NetworkMonitor) {

    companion object {
        private const val TAG = "GeminiTutorRepo"
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val CHAT_TIMEOUT_MS = 30_000L
        private const val STRUCTURED_TIMEOUT_MS = 45_000L

        private const val SYSTEM_PROMPT =
            "Tu es Fianarana, un tuteur patient pour des élèves de Madagascar " +
                "(programme malgache : CEPE, BEPC, baccalauréat). Réponds en français simple et clair, " +
                "sauf si l'élève demande le malagasy ou une autre langue. Sois bref et structuré : " +
                "l'élève lit sur un téléphone. Si tu n'es pas sûr d'un fait, dis-le au lieu de l'inventer."
    }

    private val textModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content { text(SYSTEM_PROMPT) },
        )
    }

    private val flashcardsModel by lazy {
        val cardSchema = Schema.obj(
            properties = mapOf(
                "q" to Schema.string(description = "Question courte au recto de la carte mémoire"),
                "a" to Schema.string(description = "Réponse claire et concise au verso"),
            )
        )
        val rootSchema = Schema.obj(
            properties = mapOf(
                "cards" to Schema.array(
                    items = cardSchema,
                    description = "Liste de cartes mémoire pour réviser"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content { text(SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = rootSchema
            }
        )
    }

    private val quizModel by lazy {
        val questionSchema = Schema.obj(
            properties = mapOf(
                "q" to Schema.string(description = "Question à choix multiples"),
                "options" to Schema.array(
                    items = Schema.string(),
                    description = "Exactement 4 propositions de réponse"
                ),
                "answer" to Schema.integer(description = "Indice de 0 à 3 de la bonne proposition"),
                "why" to Schema.string(description = "Explication courte en une phrase"),
            )
        )
        val rootSchema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = questionSchema,
                    description = "Liste de questions QCM"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content { text(SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = rootSchema
            }
        )
    }

    fun streamChat(
        userMessage: String,
        history: List<ChatMessageEntity>,
        allNotes: List<NoteEntity>,
        selectedNote: NoteEntity?,
        forceOffline: Boolean = false,
    ): Flow<StreamChunkResult> = flow {
        if (forceOffline || !networkMonitor.checkCurrentlyOnline()) {
            val offline = OfflineTutorEngine.answerOffline(userMessage, allNotes, selectedNote)
            emit(StreamChunkResult.Completed(offline.text, isOffline = true))
            return@flow
        }

        val noteCtx = selectedNote?.let {
            "\n\nL'élève travaille actuellement sur cette fiche (« ${it.title} » — ${it.subjectName}) :\n" +
                it.body.take(5000)
        }.orEmpty()

        val recentHistory = buildValidChatHistory(history)

        val promptToSend = if (noteCtx.isNotBlank()) "$userMessage$noteCtx" else userMessage
        val sb = StringBuilder()

        try {
            withTimeout(CHAT_TIMEOUT_MS) {
                val chat = textModel.startChat(history = recentHistory)
                chat.sendMessageStream(promptToSend).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        sb.append(piece)
                        emit(StreamChunkResult.Partial(sb.toString(), isOffline = false))
                    }
                }
            }
            val finalResult = sb.toString().trim()
            if (finalResult.isBlank()) {
                throw IllegalStateException("Gemini a renvoyé une réponse vide.")
            }
            emit(StreamChunkResult.Completed(finalResult, isOffline = false))
        } catch (e: TimeoutCancellationException) {
            if (!currentCoroutineContext().isActive) throw e
            val partial = sb.toString().trim()
            if (partial.isNotBlank()) {
                Log.w(TAG, "Gemini chat timed out after partial output; returning partial text")
                emit(StreamChunkResult.Completed(partial, isOffline = false))
            } else {
                Log.w(TAG, "Gemini chat timed out (${CHAT_TIMEOUT_MS}ms); falling back to offline engine", e)
                val offline = OfflineTutorEngine.answerOffline(userMessage, allNotes, selectedNote)
                emit(StreamChunkResult.Completed(offline.text, isOffline = true))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isLikelyNetworkError(e)) {
                Log.w(TAG, "Network unreachable during chat, falling back to offline engine", e)
                val offline = OfflineTutorEngine.answerOffline(userMessage, allNotes, selectedNote)
                emit(StreamChunkResult.Completed(offline.text, isOffline = true))
            } else {
                Log.e(TAG, "Gemini chat failed", e)
                throw e
            }
        }
    }.flowOn(Dispatchers.IO)

    fun streamNoteSummary(note: NoteEntity, forceOffline: Boolean = false): Flow<StreamChunkResult> =
        streamSinglePrompt(
            prompt = "Résume cette fiche de révision en 5 points clés au maximum, avec des phrases courtes.\n\n" +
                "« ${note.title} » (${note.subjectName})\n\n${note.body.take(6000)}",
            offlineProducer = { OfflineTutorEngine.summarizeNoteOffline(note) },
            forceOffline = forceOffline,
        )

    fun streamSimpleExplanation(note: NoteEntity, forceOffline: Boolean = false): Flow<StreamChunkResult> =
        streamSinglePrompt(
            prompt = "Explique ce cours très simplement, comme à un élève de 12 ans. " +
                "Donne un exemple concret de la vie à Madagascar quand c'est pertinent.\n\n" +
                "« ${note.title} » (${note.subjectName})\n\n${note.body.take(6000)}",
            offlineProducer = { OfflineTutorEngine.explainSimplyOffline(note) },
            forceOffline = forceOffline,
        )

    fun streamDraftNote(
        title: String,
        subject: String,
        existingBody: String,
        forceOffline: Boolean = false,
    ): Flow<StreamChunkResult> {
        val extra = if (existingBody.isNotBlank()) {
            "\n\nVoici mes notes à compléter et corriger :\n${existingBody.take(4000)}"
        } else ""
        val prompt = "Rédige une fiche de révision claire sur « $title » (matière : $subject), " +
            "en 120 à 180 mots : une définition, les points clés en liste courte avec des tirets, " +
            "un exemple. N'utilise pas de syntaxe markdown complexe.$extra"
        return streamSinglePrompt(
            prompt = prompt,
            offlineProducer = { OfflineTutorEngine.draftNoteOffline(title, subject, existingBody) },
            forceOffline = forceOffline,
        )
    }

    private fun streamSinglePrompt(
        prompt: String,
        offlineProducer: () -> String,
        forceOffline: Boolean,
    ): Flow<StreamChunkResult> = flow {
        if (forceOffline || !networkMonitor.checkCurrentlyOnline()) {
            emit(StreamChunkResult.Completed(offlineProducer(), isOffline = true))
            return@flow
        }
        val sb = StringBuilder()
        try {
            withTimeout(CHAT_TIMEOUT_MS) {
                textModel.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        sb.append(piece)
                        emit(StreamChunkResult.Partial(sb.toString(), isOffline = false))
                    }
                }
            }
            val finalResult = sb.toString().trim()
            if (finalResult.isBlank()) {
                throw IllegalStateException("Gemini a renvoyé une réponse vide.")
            }
            emit(StreamChunkResult.Completed(finalResult, isOffline = false))
        } catch (e: TimeoutCancellationException) {
            if (!currentCoroutineContext().isActive) throw e
            val partial = sb.toString().trim()
            if (partial.isNotBlank()) {
                Log.w(TAG, "Gemini stream timed out after partial output; returning partial text")
                emit(StreamChunkResult.Completed(partial, isOffline = false))
            } else {
                Log.w(TAG, "Gemini stream timed out (${CHAT_TIMEOUT_MS}ms); using offline engine", e)
                emit(StreamChunkResult.Completed(offlineProducer(), isOffline = true))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isLikelyNetworkError(e)) {
                Log.w(TAG, "Network unreachable during stream, using offline engine", e)
                emit(StreamChunkResult.Completed(offlineProducer(), isOffline = true))
            } else {
                Log.e(TAG, "Gemini stream failed", e)
                throw e
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateFlashcards(
        sourceText: String,
        allNotes: List<NoteEntity>,
        count: Int,
        forceOffline: Boolean = false,
    ): GeneratedCardsResult {
        if (forceOffline || !networkMonitor.checkCurrentlyOnline()) {
            return GeneratedCardsResult(
                cards = OfflineTutorEngine.generateFlashcardsOffline(sourceText, allNotes, count),
                isOffline = true,
            )
        }
        return try {
            val response = withTimeout(STRUCTURED_TIMEOUT_MS) {
                flashcardsModel.generateContent(
                    "Crée exactement $count cartes mémoire (question courte au recto, réponse concise au verso) " +
                        "pour réviser ce contenu ou ce sujet :\n\n${sourceText.take(6000)}"
                )
            }
            val raw = response.text ?: throw IllegalStateException("Réponse vide de Gemini.")
            val root = JSONObject(raw)
            val arr = root.optJSONArray("cards") ?: JSONArray()
            val out = mutableListOf<Pair<String, String>>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val q = obj.optString("q").trim()
                val a = obj.optString("a").trim()
                if (q.isNotBlank() && a.isNotBlank()) {
                    out += q to a
                }
            }
            if (out.isEmpty()) throw IllegalStateException("Aucune carte valide générée.")
            GeneratedCardsResult(out.take(20), isOffline = false)
        } catch (e: TimeoutCancellationException) {
            if (!currentCoroutineContext().isActive) throw e
            Log.w(TAG, "Flashcard generation timed out (${STRUCTURED_TIMEOUT_MS}ms); using offline engine", e)
            GeneratedCardsResult(
                cards = OfflineTutorEngine.generateFlashcardsOffline(sourceText, allNotes, count),
                isOffline = true,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isLikelyNetworkError(e)) {
                Log.w(TAG, "Network unreachable for flashcards, using offline engine", e)
                GeneratedCardsResult(
                    cards = OfflineTutorEngine.generateFlashcardsOffline(sourceText, allNotes, count),
                    isOffline = true,
                )
            } else {
                Log.e(TAG, "Gemini flashcards generation failed", e)
                throw e
            }
        }
    }

    suspend fun generateQuiz(
        sourceText: String,
        count: Int,
        forceOffline: Boolean = false,
    ): GeneratedQuizResult {
        if (forceOffline || !networkMonitor.checkCurrentlyOnline()) {
            return GeneratedQuizResult(
                questions = OfflineTutorEngine.generateQuizOffline(sourceText, count),
                isOffline = true,
            )
        }
        return try {
            val response = withTimeout(STRUCTURED_TIMEOUT_MS) {
                quizModel.generateContent(
                    "Crée un quiz de $count questions à choix multiples (4 propositions, une seule bonne) " +
                        "sur ce contenu ou ce sujet :\n\n${sourceText.take(6000)}"
                )
            }
            val raw = response.text ?: throw IllegalStateException("Réponse vide de Gemini.")
            val root = JSONObject(raw)
            val arr = root.optJSONArray("questions") ?: JSONArray()
            val parsed = parseQuizArray(arr)
            if (parsed.isEmpty()) throw IllegalStateException("Aucune question valide générée.")
            GeneratedQuizResult(parsed.take(12), isOffline = false)
        } catch (e: TimeoutCancellationException) {
            if (!currentCoroutineContext().isActive) throw e
            Log.w(TAG, "Quiz generation timed out (${STRUCTURED_TIMEOUT_MS}ms); using offline engine", e)
            GeneratedQuizResult(
                questions = OfflineTutorEngine.generateQuizOffline(sourceText, count),
                isOffline = true,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isLikelyNetworkError(e)) {
                Log.w(TAG, "Network unreachable for quiz, using offline engine", e)
                GeneratedQuizResult(
                    questions = OfflineTutorEngine.generateQuizOffline(sourceText, count),
                    isOffline = true,
                )
            } else {
                Log.e(TAG, "Gemini quiz generation failed", e)
                throw e
            }
        }
    }

    internal fun buildValidChatHistory(history: List<ChatMessageEntity>): List<Content> {
        val alternating = mutableListOf<ChatMessageEntity>()
        for (msg in history.takeLast(16)) {
            if (msg.content.isBlank()) continue
            val role = if (msg.role == "user") "user" else "model"
            if (alternating.isEmpty()) {
                if (role == "user") alternating += msg
            } else {
                val prevRole = if (alternating.last().role == "user") "user" else "model"
                if (role != prevRole) {
                    alternating += msg
                }
            }
        }
        if (alternating.isNotEmpty() && alternating.last().role == "user") {
            alternating.removeAt(alternating.lastIndex)
        }
        return alternating.takeLast(12).map { msg ->
            val role = if (msg.role == "user") "user" else "model"
            content(role) { text(msg.content) }
        }
    }

    internal fun isLikelyNetworkError(e: Throwable): Boolean {
        var cur: Throwable? = e
        while (cur != null) {
            if (cur is UnknownHostException ||
                cur is ConnectException ||
                cur is SocketTimeoutException ||
                cur is IOException ||
                cur.javaClass.name.contains("Timeout", ignoreCase = true) ||
                cur.javaClass.name.contains("UnresolvedAddress", ignoreCase = true)
            ) {
                return true
            }
            val msg = cur.message?.lowercase().orEmpty()
            if (msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") ||
                msg.contains("network is unreachable") ||
                msg.contains("no address associated with hostname") ||
                msg.contains("timed out") ||
                msg.contains("timeout") ||
                msg.contains("connection reset") ||
                msg.contains("connection refused") ||
                msg.contains("connection aborted") ||
                msg.contains("broken pipe")
            ) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    fun serializeQuiz(questions: List<QuizQuestion>): String {
        val arr = JSONArray()
        questions.forEach { q ->
            arr.put(
                JSONObject().apply {
                    put("q", q.question)
                    put("options", JSONArray(q.options))
                    put("answer", q.answerIndex)
                    put("why", q.explanation)
                }
            )
        }
        return arr.toString()
    }

    fun deserializeQuiz(json: String): List<QuizQuestion> {
        if (json.isBlank()) return emptyList()
        return runCatching { parseQuizArray(JSONArray(json)) }.getOrDefault(emptyList())
    }

    private fun parseQuizArray(arr: JSONArray): List<QuizQuestion> {
        val out = mutableListOf<QuizQuestion>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val qText = obj.optString("q").trim()
            val optsArr = obj.optJSONArray("options") ?: continue
            val opts = (0 until optsArr.length()).map { optsArr.optString(it).trim() }.filter { it.isNotBlank() }
            val ans = obj.optInt("answer", -1)
            val why = obj.optString("why").trim()
            if (qText.isNotBlank() && opts.size >= 2 && ans in opts.indices) {
                val correct = opts[ans]
                val shuffled = opts.shuffled()
                out += QuizQuestion(
                    question = qText,
                    options = shuffled,
                    answerIndex = shuffled.indexOf(correct),
                    explanation = why,
                )
            }
        }
        return out
    }
}
