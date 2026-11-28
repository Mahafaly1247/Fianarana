package com.example.firebase

import androidx.annotation.Keep
import com.example.data.AgendaItemEntity
import com.example.data.AlarmEntity
import com.example.data.ChatMessageEntity
import com.example.data.FlashcardDeckEntity
import com.example.data.FlashcardEntity
import com.example.data.NoteEntity
import com.example.data.QuizQuestion
import com.example.data.QuizResultEntity
import com.example.data.ScheduleSlotEntity
import com.example.data.SlotCompletionEntity
import com.example.data.StudyDayEntity
import com.example.data.SubjectEntity
import com.example.data.UserProfileEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val examName: String = "BEPC",
    val examDateIso: String = "",
    val weeklyGoalHours: Double = 8.0,
    val snoozeMinutes: Int = 5,
    val keepScreenOn: Boolean = false,
    val points: Int = 0,
    val sampleBannerVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(seeded: Boolean = true): UserProfileEntity = UserProfileEntity(
        id = 1,
        name = name.take(80),
        examName = examName.ifBlank { "BEPC" }.take(60),
        examDateIso = examDateIso.take(20),
        weeklyGoalHours = weeklyGoalHours.coerceIn(0.0, 168.0),
        snoozeMinutes = snoozeMinutes.coerceIn(1, 60),
        keepScreenOn = keepScreenOn,
        points = points.coerceAtLeast(0),
        sampleBannerVisible = sampleBannerVisible,
        seeded = seeded,
    )

    companion object {
        fun toCreateMap(userId: String, entity: UserProfileEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "name" to entity.name.take(80),
            "examName" to entity.examName.ifBlank { "BEPC" }.take(60),
            "examDateIso" to entity.examDateIso.take(20),
            "weeklyGoalHours" to entity.weeklyGoalHours.coerceIn(0.0, 168.0),
            "snoozeMinutes" to entity.snoozeMinutes.coerceIn(1, 60),
            "keepScreenOn" to entity.keepScreenOn,
            "points" to entity.points.coerceAtLeast(0),
            "sampleBannerVisible" to entity.sampleBannerVisible,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        fun toUpdateMap(entity: UserProfileEntity): Map<String, Any> = mapOf(
            "name" to entity.name.take(80),
            "examName" to entity.examName.ifBlank { "BEPC" }.take(60),
            "examDateIso" to entity.examDateIso.take(20),
            "weeklyGoalHours" to entity.weeklyGoalHours.coerceIn(0.0, 168.0),
            "snoozeMinutes" to entity.snoozeMinutes.coerceIn(1, 60),
            "keepScreenOn" to entity.keepScreenOn,
            "points" to entity.points.coerceAtLeast(0),
            "sampleBannerVisible" to entity.sampleBannerVisible,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreSubject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorIndex: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): SubjectEntity = SubjectEntity(
        id = id,
        name = name.ifBlank { "Matière" },
        colorIndex = colorIndex.coerceIn(0, 10),
    )

    companion object {
        fun toCreateMap(userId: String, entity: SubjectEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "name" to entity.name.ifBlank { "Matière" }.take(80),
            "colorIndex" to entity.colorIndex.coerceIn(0, 10),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subjectName: String = "",
    val body: String = "",
    val exampleNote: Boolean = false,
    val clientCreatedMillis: Long = 0L,
    val cachedSummary: String? = null,
    val cachedSimpleExplanation: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): NoteEntity = NoteEntity(
        id = id,
        title = title,
        subjectName = subjectName,
        body = body,
        createdAt = clientCreatedMillis.takeIf { it > 0L } ?: createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        isExample = exampleNote,
        cachedSummary = cachedSummary,
        cachedSimpleExplanation = cachedSimpleExplanation,
    )

    companion object {
        fun toCreateMap(userId: String, entity: NoteEntity): Map<String, Any> = mapOf<String, Any?>(
            "userId" to userId,
            "title" to entity.title.ifBlank { "Sans titre" }.take(200),
            "subjectName" to entity.subjectName.take(80),
            "body" to entity.body.take(50000),
            "exampleNote" to entity.isExample,
            "clientCreatedMillis" to entity.createdAt.coerceAtLeast(0L),
            "cachedSummary" to entity.cachedSummary?.take(30000),
            "cachedSimpleExplanation" to entity.cachedSimpleExplanation?.take(30000),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }

        fun toUpdateMap(entity: NoteEntity): Map<String, Any> = mapOf<String, Any?>(
            "title" to entity.title.ifBlank { "Sans titre" }.take(200),
            "subjectName" to entity.subjectName.take(80),
            "body" to entity.body.take(50000),
            "exampleNote" to entity.isExample,
            "cachedSummary" to entity.cachedSummary?.take(30000),
            "cachedSimpleExplanation" to entity.cachedSimpleExplanation?.take(30000),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreDeck(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val noteId: String = "",
    val exampleDeck: Boolean = false,
    val clientCreatedMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): FlashcardDeckEntity = FlashcardDeckEntity(
        id = id,
        title = title,
        noteId = noteId,
        isExample = exampleDeck,
        createdAt = clientCreatedMillis.takeIf { it > 0L } ?: createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )

    companion object {
        fun toCreateMap(userId: String, entity: FlashcardDeckEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "title" to entity.title.ifBlank { "Paquet" }.take(200),
            "noteId" to entity.noteId.take(128),
            "exampleDeck" to entity.isExample,
            "clientCreatedMillis" to entity.createdAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreFlashcard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deckId: String = "",
    val question: String = "",
    val answer: String = "",
    val known: Boolean = false,
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): FlashcardEntity = FlashcardEntity(
        id = id,
        deckId = deckId,
        question = question,
        answer = answer,
        known = known,
        sortOrder = sortOrder,
    )

    companion object {
        fun toCreateMap(userId: String, entity: FlashcardEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "deckId" to entity.deckId,
            "question" to entity.question.ifBlank { "Question" }.take(2000),
            "answer" to entity.answer.ifBlank { "Réponse" }.take(2000),
            "known" to entity.known,
            "sortOrder" to entity.sortOrder.coerceIn(0, 10000),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreScheduleSlot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayOfWeek: Int = 1,
    val startTime: String = "08:00",
    val endTime: String = "09:00",
    val subjectId: String = "",
    val kind: String = "cours",
    val place: String = "",
    val alarmLeadMinutes: Int? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): ScheduleSlotEntity = ScheduleSlotEntity(
        id = id,
        dayOfWeek = dayOfWeek.coerceIn(1, 7),
        startTime = startTime,
        endTime = endTime,
        subjectId = subjectId,
        kind = if (kind == "revision") "revision" else "cours",
        place = place,
        alarmLeadMinutes = alarmLeadMinutes?.coerceIn(0, 1440),
    )

    companion object {
        fun toCreateMap(userId: String, entity: ScheduleSlotEntity): Map<String, Any> = mapOf<String, Any?>(
            "userId" to userId,
            "dayOfWeek" to entity.dayOfWeek.coerceIn(1, 7),
            "startTime" to entity.startTime.take(10),
            "endTime" to entity.endTime.take(10),
            "subjectId" to entity.subjectId.take(128),
            "kind" to if (entity.kind == "revision") "revision" else "cours",
            "place" to entity.place.take(100),
            "alarmLeadMinutes" to entity.alarmLeadMinutes?.coerceIn(0, 1440),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }

        fun toUpdateMap(entity: ScheduleSlotEntity): Map<String, Any> = mapOf(
            "dayOfWeek" to entity.dayOfWeek.coerceIn(1, 7),
            "startTime" to entity.startTime.take(10),
            "endTime" to entity.endTime.take(10),
            "subjectId" to entity.subjectId.take(128),
            "kind" to if (entity.kind == "revision") "revision" else "cours",
            "place" to entity.place.take(100),
            "alarmLeadMinutes" to (entity.alarmLeadMinutes?.coerceIn(0, 1440) ?: FieldValue.delete()),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreSlotCompletion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val completionKey: String = "",
    val completedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): SlotCompletionEntity = SlotCompletionEntity(
        completionKey = completionKey.ifBlank { id.replace("_", "@") },
        completedAt = completedAtMillis,
    )

    companion object {
        fun docIdForKey(completionKey: String): String =
            completionKey.replace("@", "_").replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)

        fun toCreateMap(userId: String, entity: SlotCompletionEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "completionKey" to entity.completionKey.take(160),
            "completedAtMillis" to entity.completedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreAgendaItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val timeStr: String = "",
    val title: String = "",
    val subjectId: String = "",
    val type: String = "tache",
    val done: Boolean = false,
    val alarmLeadMinutes: Int? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): AgendaItemEntity = AgendaItemEntity(
        id = id,
        dateIso = dateIso,
        timeStr = timeStr,
        title = title,
        subjectId = subjectId,
        type = when (type) {
            "devoir", "examen", "tache" -> type
            else -> "tache"
        },
        done = done,
        alarmLeadMinutes = alarmLeadMinutes?.coerceIn(0, 1440),
    )

    companion object {
        private fun safeType(raw: String): String = when (raw) {
            "devoir", "examen", "tache" -> raw
            else -> "tache"
        }

        fun toCreateMap(userId: String, entity: AgendaItemEntity): Map<String, Any> = mapOf<String, Any?>(
            "userId" to userId,
            "dateIso" to entity.dateIso.take(20),
            "timeStr" to entity.timeStr.take(10),
            "title" to entity.title.ifBlank { "Tâche" }.take(200),
            "subjectId" to entity.subjectId.take(128),
            "type" to safeType(entity.type),
            "done" to entity.done,
            "alarmLeadMinutes" to entity.alarmLeadMinutes?.coerceIn(0, 1440),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }

        fun toUpdateMap(entity: AgendaItemEntity): Map<String, Any> = mapOf(
            "dateIso" to entity.dateIso.take(20),
            "timeStr" to entity.timeStr.take(10),
            "title" to entity.title.ifBlank { "Tâche" }.take(200),
            "subjectId" to entity.subjectId.take(128),
            "type" to safeType(entity.type),
            "done" to entity.done,
            "alarmLeadMinutes" to (entity.alarmLeadMinutes?.coerceIn(0, 1440) ?: FieldValue.delete()),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreAlarm(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "Réveil",
    val timeStr: String = "06:30",
    val daysCsv: String = "",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): AlarmEntity = AlarmEntity(
        id = id,
        label = label.ifBlank { "Réveil" },
        timeStr = timeStr,
        daysCsv = daysCsv,
        enabled = enabled,
    )

    companion object {
        fun toCreateMap(userId: String, entity: AlarmEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "label" to entity.label.ifBlank { "Réveil" }.take(100),
            "timeStr" to entity.timeStr.ifBlank { "06:30" }.take(10),
            "daysCsv" to entity.daysCsv.take(30),
            "enabled" to entity.enabled,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        fun toUpdateMap(entity: AlarmEntity): Map<String, Any> = mapOf(
            "label" to entity.label.ifBlank { "Réveil" }.take(100),
            "timeStr" to entity.timeStr.ifBlank { "06:30" }.take(10),
            "daysCsv" to entity.daysCsv.take(30),
            "enabled" to entity.enabled,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreQuizResult(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val score: Int = 0,
    val total: Int = 1,
    val dateMillis: Long = 0L,
    val questions: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): QuizResultEntity {
        val parsed = questions.mapNotNull { m ->
            val q = (m["question"] as? String).orEmpty()
            @Suppress("UNCHECKED_CAST")
            val opts = (m["options"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val ans = (m["answerIndex"] as? Number)?.toInt() ?: 0
            val exp = (m["explanation"] as? String).orEmpty()
            if (q.isNotBlank() && opts.isNotEmpty()) {
                QuizQuestion(q, opts, ans, exp)
            } else null
        }
        val arr = JSONArray()
        parsed.forEach { q ->
            arr.put(
                JSONObject().apply {
                    put("question", q.question)
                    put("options", JSONArray(q.options))
                    put("answerIndex", q.answerIndex)
                    put("explanation", q.explanation)
                }
            )
        }

        return QuizResultEntity(
            id = id,
            title = title,
            score = score.coerceAtLeast(0),
            total = total.coerceAtLeast(1),
            dateMillis = dateMillis,
            questionsJson = arr.toString(),
        )
    }

    companion object {
        fun toCreateMap(userId: String, entity: QuizResultEntity): Map<String, Any> {
            val parsedQuestions = runCatching {
                val arr = JSONArray(entity.questionsJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val optsArr = obj.optJSONArray("options") ?: continue
                        val opts = buildList {
                            for (j in 0 until optsArr.length()) {
                                add(optsArr.optString(j))
                            }
                        }
                        val q = obj.optString("question").trim()
                        if (q.isNotEmpty() && opts.isNotEmpty()) {
                            add(
                                QuizQuestion(
                                    question = q,
                                    options = opts,
                                    answerIndex = obj.optInt("answerIndex", 0),
                                    explanation = obj.optString("explanation", ""),
                                )
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())

            val questionMaps = parsedQuestions.take(30).map { q ->
                mapOf(
                    "question" to q.question.take(500),
                    "options" to q.options.take(6).map { it.take(200) },
                    "answerIndex" to q.answerIndex.coerceIn(0, 5),
                    "explanation" to q.explanation.take(500),
                )
            }

            return mapOf(
                "userId" to userId,
                "title" to entity.title.ifBlank { "Quiz" }.take(200),
                "score" to entity.score.coerceIn(0, 100),
                "total" to entity.total.coerceIn(1, 100),
                "dateMillis" to entity.dateMillis.coerceAtLeast(0L),
                "questions" to questionMaps,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreStudyDay(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): StudyDayEntity = StudyDayEntity(dateIso = dateIso.ifBlank { id })

    companion object {
        fun toCreateMap(userId: String, dateIso: String): Map<String, Any> = mapOf(
            "userId" to userId,
            "dateIso" to dateIso.take(20),
            "createdAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val offlineResponse: Boolean = false,
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): ChatMessageEntity = ChatMessageEntity(
        id = id,
        role = if (role == "model") "model" else "user",
        content = content,
        isOfflineResponse = offlineResponse,
        timestamp = timestampMillis,
    )

    companion object {
        fun toCreateMap(userId: String, entity: ChatMessageEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "role" to if (entity.role == "model") "model" else "user",
            "content" to entity.content.ifBlank { "..." }.take(30000),
            "offlineResponse" to entity.isOfflineResponse,
            "timestampMillis" to entity.timestamp.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
        )
    }
}
