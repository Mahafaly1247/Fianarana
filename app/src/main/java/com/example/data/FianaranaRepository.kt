package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID

data class DeckWithCards(
    val deck: FlashcardDeckEntity,
    val cards: List<FlashcardEntity>,
) {
    val knownCount: Int get() = cards.count { it.known }
    val totalCount: Int get() = cards.size
}

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String,
)

data class TimelineEvent(
    val key: String,
    val id: String,
    val refType: String, // "slot" | "item" | "alarm"
    val date: LocalDate,
    val time: LocalTime?,
    val endTime: LocalTime?,
    val kind: String,    // "cours" | "revision" | "reveil" | "devoir" | "examen" | "tache"
    val title: String,
    val subjectId: String,
    val place: String,
    val alarmLeadMinutes: Int?,
    val done: Boolean,
    val completionKey: String = "",
)

data class WeekStats(
    val totalPlannedMinutes: Int,
    val doneMinutes: Int,
    val totalSessions: Int,
    val doneSessions: Int,
)

class FianaranaRepository(private val dao: FianaranaDao) {

    val profile: Flow<UserProfileEntity?> = dao.observeProfile()
    val subjects: Flow<List<SubjectEntity>> = dao.observeSubjects()
    val notes: Flow<List<NoteEntity>> = dao.observeNotes()
    val slots: Flow<List<ScheduleSlotEntity>> = dao.observeSlots()
    val completions: Flow<List<SlotCompletionEntity>> = dao.observeCompletions()
    val agendaItems: Flow<List<AgendaItemEntity>> = dao.observeAgendaItems()
    val alarms: Flow<List<AlarmEntity>> = dao.observeAlarms()
    val quizResults: Flow<List<QuizResultEntity>> = dao.observeQuizResults()
    val studyDays: Flow<List<StudyDayEntity>> = dao.observeStudyDays()
    val chatMessages: Flow<List<ChatMessageEntity>> = dao.observeChatMessages()

    val decksWithCards: Flow<List<DeckWithCards>> = combine(
        dao.observeDecks(),
        dao.observeAllFlashcards()
    ) { decks, cards ->
        val grouped = cards.groupBy { it.deckId }
        decks.map { deck ->
            DeckWithCards(deck = deck, cards = grouped[deck.id].orEmpty())
        }
    }

    suspend fun ensureSeeded() {
        val existing = dao.getProfileOnce()
        if (existing != null && existing.seeded) return

        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        fun dayOffset(days: Long) = today.plusDays(days).toString()

        val defaultSubjects = listOf(
            SubjectEntity("math", "Maths", 0),
            SubjectEntity("phy", "Physique-Chimie", 1),
            SubjectEntity("svt", "SVT", 2),
            SubjectEntity("fra", "Français", 3),
            SubjectEntity("ang", "Anglais", 4),
            SubjectEntity("hg", "Histoire-Géo", 5),
            SubjectEntity("mlg", "Malagasy", 2),
            SubjectEntity("phi", "Philosophie", 3),
            SubjectEntity("other", "Autre", 4),
        )
        dao.insertSubjects(defaultSubjects)

        val defaultNotes = listOf(
            NoteEntity(
                id = "ex-hist",
                title = "L'indépendance de Madagascar",
                subjectName = "Histoire-Géo",
                body = "Madagascar devient une colonie française en 1896. Le soulèvement du 29 mars 1947 est réprimé.\n\nLa loi-cadre Defferre (1956) prépare l'autonomie. La République malgache est proclamée le 14 octobre 1958, au sein de la Communauté française.\n\nL'indépendance est proclamée le 26 juin 1960. Philibert Tsiranana devient le premier président. Le 26 juin est la fête nationale.",
                createdAt = now - 3000L,
                isExample = true,
            ),
            NoteEntity(
                id = "ex-pyth",
                title = "Théorème de Pythagore",
                subjectName = "Maths",
                body = "Dans un triangle rectangle, le carré de l'hypoténuse est égal à la somme des carrés des deux autres côtés.\n\nSi ABC est rectangle en A : BC² = AB² + AC².\nL'hypoténuse est le côté opposé à l'angle droit. C'est le plus long côté.\n\nExemple : AB = 3 cm et AC = 4 cm donnent BC² = 9 + 16 = 25, donc BC = 5 cm.\n\nRéciproque : si BC² = AB² + AC², alors le triangle est rectangle en A.",
                createdAt = now - 2000L,
                isExample = true,
            ),
            NoteEntity(
                id = "ex-photo",
                title = "La photosynthèse",
                subjectName = "SVT",
                body = "La photosynthèse est la fabrication de matière organique (glucose) par les plantes vertes, à partir d'eau, de gaz carbonique (CO₂) et d'énergie lumineuse.\n\nElle a lieu dans les chloroplastes, grâce à la chlorophylle.\n\nÉquation : 6 CO₂ + 6 H₂O + lumière → C₆H₁₂O₆ + 6 O₂\n\nL'eau et les sels minéraux entrent par les racines. Le CO₂ entre par les stomates des feuilles. Le dioxygène est rejeté. Le glucose sert à la croissance ou est stocké sous forme d'amidon.",
                createdAt = now - 1000L,
                isExample = true,
            ),
        )
        dao.insertNotes(defaultNotes)

        val defaultDeck = FlashcardDeckEntity(
            id = "ex-deck",
            title = "Pythagore",
            noteId = "ex-pyth",
            isExample = true,
            createdAt = now,
        )
        val defaultCards = listOf(
            FlashcardEntity(
                id = "ex-c1",
                deckId = "ex-deck",
                question = "Que dit le théorème de Pythagore ?",
                answer = "Dans un triangle rectangle, le carré de l'hypoténuse est égal à la somme des carrés des deux autres côtés.",
                known = false,
                sortOrder = 0,
            ),
            FlashcardEntity(
                id = "ex-c2",
                deckId = "ex-deck",
                question = "Qu'est-ce que l'hypoténuse ?",
                answer = "Le côté opposé à l'angle droit. C'est le plus long côté du triangle rectangle.",
                known = false,
                sortOrder = 1,
            ),
            FlashcardEntity(
                id = "ex-c3",
                deckId = "ex-deck",
                question = "AB = 3 cm et AC = 4 cm, triangle rectangle en A. Combien mesure BC ?",
                answer = "BC² = 9 + 16 = 25, donc BC = 5 cm.",
                known = false,
                sortOrder = 2,
            ),
            FlashcardEntity(
                id = "ex-c4",
                deckId = "ex-deck",
                question = "À quoi sert la réciproque de Pythagore ?",
                answer = "À prouver qu'un triangle est rectangle : si BC² = AB² + AC², alors il est rectangle en A.",
                known = false,
                sortOrder = 3,
            ),
        )
        dao.insertDeckWithCards(defaultDeck, defaultCards)

        val defaultSlots = listOf(
            ScheduleSlotEntity(newId(), 1, "08:00", "10:00", "math", "cours", "Salle B12", null),
            ScheduleSlotEntity(newId(), 1, "14:00", "15:30", "phy", "cours", "Labo 2", null),
            ScheduleSlotEntity(newId(), 1, "18:00", "19:30", "math", "revision", "", 10),
            ScheduleSlotEntity(newId(), 2, "08:00", "09:30", "ang", "cours", "Salle A4", null),
            ScheduleSlotEntity(newId(), 2, "10:00", "12:00", "svt", "cours", "Salle C3", null),
            ScheduleSlotEntity(newId(), 2, "17:30", "19:00", "phy", "revision", "", 10),
            ScheduleSlotEntity(newId(), 3, "08:00", "10:00", "fra", "cours", "Salle B7", null),
            ScheduleSlotEntity(newId(), 3, "18:00", "19:00", "ang", "revision", "", 10),
            ScheduleSlotEntity(newId(), 4, "08:00", "10:00", "math", "cours", "Salle B12", null),
            ScheduleSlotEntity(newId(), 4, "14:00", "16:00", "hg", "cours", "Salle A1", null),
            ScheduleSlotEntity(newId(), 4, "18:00", "19:30", "svt", "revision", "", 10),
            ScheduleSlotEntity(newId(), 5, "08:00", "09:30", "phy", "cours", "Labo 2", null),
            ScheduleSlotEntity(newId(), 5, "17:00", "18:30", "hg", "revision", "", 10),
            ScheduleSlotEntity(newId(), 6, "09:00", "11:00", "math", "revision", "", 15),
        )
        dao.insertSlots(defaultSlots)

        val defaultAgenda = listOf(
            AgendaItemEntity(newId(), dayOffset(0), "", "Relire les notes d'Histoire", "hg", "tache", false, null),
            AgendaItemEntity(newId(), dayOffset(1), "", "Série d'exercices n°4", "math", "devoir", false, null),
            AgendaItemEntity(newId(), dayOffset(3), "", "Préparer l'exposé", "ang", "tache", false, null),
            AgendaItemEntity(newId(), dayOffset(9), "08:00", "Contrôle chapitre 3", "phy", "examen", false, 60),
            AgendaItemEntity(newId(), dayOffset(16), "09:00", "Examen blanc BEPC", "math", "examen", false, 60),
        )
        dao.insertAgendaItems(defaultAgenda)

        val defaultAlarms = listOf(
            AlarmEntity(newId(), "Réveil", "06:30", "1,2,3,4,5", true),
            AlarmEntity(newId(), "Réveil week-end", "08:00", "6,7", false),
        )
        dao.insertAlarms(defaultAlarms)

        dao.upsertProfile(
            UserProfileEntity(
                id = 1,
                name = "",
                examName = "BEPC",
                examDateIso = dayOffset(45),
                weeklyGoalHours = 8.0,
                snoozeMinutes = 5,
                keepScreenOn = false,
                points = 0,
                sampleBannerVisible = true,
                seeded = true,
            )
        )
    }

    suspend fun getProfileOnce(): UserProfileEntity? = dao.getProfileOnce()
    suspend fun getAllSubjectsOnce(): List<SubjectEntity> = dao.getAllSubjectsOnce()
    suspend fun getAllNotesOnce(): List<NoteEntity> = dao.getAllNotesOnce()
    suspend fun getAllDecksOnce(): List<FlashcardDeckEntity> = dao.getAllDecksOnce()
    suspend fun getAllFlashcardsOnce(): List<FlashcardEntity> = dao.getAllFlashcardsOnce()
    suspend fun getAllSlotsOnce(): List<ScheduleSlotEntity> = dao.getAllSlotsOnce()
    suspend fun getAllCompletionsOnce(): List<SlotCompletionEntity> = dao.getAllCompletionsOnce()
    suspend fun getAllAgendaItemsOnce(): List<AgendaItemEntity> = dao.getAllAgendaItemsOnce()
    suspend fun getAllAlarmsOnce(): List<AlarmEntity> = dao.getAllAlarmsOnce()
    suspend fun getAllQuizResultsOnce(): List<QuizResultEntity> = dao.getAllQuizResultsOnce()
    suspend fun getAllStudyDaysOnce(): List<StudyDayEntity> = dao.getAllStudyDaysOnce()
    suspend fun getAllChatMessagesOnce(): List<ChatMessageEntity> = dao.getAllChatMessagesOnce()

    suspend fun upsertProfileFromCloud(profile: UserProfileEntity) = dao.upsertProfile(profile)
    suspend fun replaceSubjectsFromCloud(items: List<SubjectEntity>) = dao.replaceSubjectsFromCloud(items)
    suspend fun replaceNotesFromCloud(items: List<NoteEntity>) = dao.replaceNotesFromCloud(items)
    suspend fun replaceDecksAndCardsFromCloud(decks: List<FlashcardDeckEntity>, cards: List<FlashcardEntity>) =
        dao.replaceDecksAndCardsFromCloud(decks, cards)
    suspend fun replaceSlotsFromCloud(items: List<ScheduleSlotEntity>) = dao.replaceSlotsFromCloud(items)
    suspend fun replaceCompletionsFromCloud(items: List<SlotCompletionEntity>) = dao.replaceCompletionsFromCloud(items)
    suspend fun replaceAgendaItemsFromCloud(items: List<AgendaItemEntity>) = dao.replaceAgendaItemsFromCloud(items)
    suspend fun replaceAlarmsFromCloud(items: List<AlarmEntity>) = dao.replaceAlarmsFromCloud(items)
    suspend fun replaceQuizResultsFromCloud(items: List<QuizResultEntity>) = dao.replaceQuizResultsFromCloud(items)
    suspend fun replaceStudyDaysFromCloud(items: List<StudyDayEntity>) = dao.replaceStudyDaysFromCloud(items)
    suspend fun replaceChatMessagesFromCloud(items: List<ChatMessageEntity>) = dao.replaceChatMessagesFromCloud(items)

    suspend fun updateProfile(transform: (UserProfileEntity) -> UserProfileEntity): UserProfileEntity {
        val current = dao.getProfileOnce() ?: UserProfileEntity(seeded = true)
        val updated = transform(current)
        dao.upsertProfile(updated)
        return updated
    }

    suspend fun markStudyToday(): String {
        val dateIso = LocalDate.now().toString()
        dao.insertStudyDay(StudyDayEntity(dateIso))
        return dateIso
    }

    suspend fun addPoints(delta: Int): UserProfileEntity {
        return updateProfile { it.copy(points = (it.points + delta).coerceAtLeast(0)) }
    }

    suspend fun saveNote(
        id: String?,
        title: String,
        subjectName: String,
        body: String,
    ): Pair<NoteEntity, Boolean> {
        val isNew = id == null
        val finalId = id ?: newId()
        val existingNote = if (id != null) {
            dao.getAllNotesOnce().firstOrNull { it.id == id }
        } else null
        val saved = NoteEntity(
            id = finalId,
            title = title.trim(),
            subjectName = subjectName,
            body = body.trim(),
            createdAt = existingNote?.createdAt ?: System.currentTimeMillis(),
            isExample = false,
            cachedSummary = existingNote?.cachedSummary,
            cachedSimpleExplanation = existingNote?.cachedSimpleExplanation,
        )
        dao.upsertNote(saved)
        if (isNew) {
            addPoints(10)
            markStudyToday()
        }
        return saved to isNew
    }

    suspend fun cacheNoteAiResult(noteId: String, summary: String? = null, simple: String? = null): NoteEntity? {
        val existing = dao.getAllNotesOnce().firstOrNull { it.id == noteId } ?: return null
        val updated = existing.copy(
            cachedSummary = summary ?: existing.cachedSummary,
            cachedSimpleExplanation = simple ?: existing.cachedSimpleExplanation,
        )
        dao.upsertNote(updated)
        return updated
    }

    suspend fun deleteNote(id: String) = dao.deleteNoteById(id)

    suspend fun createDeck(
        title: String,
        cards: List<Pair<String, String>>,
        noteId: String = "",
    ): Pair<FlashcardDeckEntity, List<FlashcardEntity>> {
        val deckId = newId()
        val deck = FlashcardDeckEntity(
            id = deckId,
            title = title.trim(),
            noteId = noteId,
            isExample = false,
            createdAt = System.currentTimeMillis(),
        )
        val entities = cards.mapIndexed { idx, pair ->
            FlashcardEntity(
                id = newId(),
                deckId = deckId,
                question = pair.first.trim(),
                answer = pair.second.trim(),
                known = false,
                sortOrder = idx,
            )
        }
        dao.insertDeckWithCards(deck, entities)
        return deck to entities
    }

    suspend fun addCardToDeck(deckId: String, question: String, answer: String, nextOrder: Int): FlashcardEntity {
        val card = FlashcardEntity(
            id = newId(),
            deckId = deckId,
            question = question.trim(),
            answer = answer.trim(),
            known = false,
            sortOrder = nextOrder,
        )
        dao.insertCards(listOf(card))
        return card
    }

    suspend fun setCardKnown(card: FlashcardEntity, known: Boolean): UserProfileEntity? {
        dao.updateCard(card.copy(known = known))
        return if (known) addPoints(2) else null
    }

    suspend fun deleteCard(cardId: String) = dao.deleteCardById(cardId)

    suspend fun deleteDeck(deckId: String) = dao.deleteDeckById(deckId)

    suspend fun addSubject(name: String, colorCount: Int): SubjectEntity {
        val id = "m" + UUID.randomUUID().toString().take(8)
        val entity = SubjectEntity(id = id, name = name.trim(), colorIndex = colorCount % 6)
        dao.insertSubject(entity)
        return entity
    }

    suspend fun saveSlot(slot: ScheduleSlotEntity) {
        dao.upsertSlot(slot)
    }

    suspend fun deleteSlot(id: String) {
        dao.deleteSlotById(id)
        dao.deleteCompletionsForSlot("$id@")
    }

    suspend fun toggleSlotCompletion(completionKey: String, currentlyDone: Boolean): Triple<Boolean, Long, UserProfileEntity?> {
        return if (currentlyDone) {
            dao.deleteCompletionByKey(completionKey)
            Triple(false, 0L, null)
        } else {
            val now = System.currentTimeMillis()
            dao.insertCompletion(SlotCompletionEntity(completionKey, now))
            markStudyToday()
            val profile = addPoints(5)
            Triple(true, now, profile)
        }
    }

    suspend fun saveAgendaItem(item: AgendaItemEntity) {
        dao.upsertAgendaItem(item)
    }

    suspend fun toggleAgendaItemDone(item: AgendaItemEntity): Pair<AgendaItemEntity, UserProfileEntity?> {
        val nextDone = !item.done
        val updated = item.copy(done = nextDone)
        dao.upsertAgendaItem(updated)
        val profile = if (nextDone) {
            markStudyToday()
            addPoints(5)
        } else null
        return updated to profile
    }

    suspend fun deleteAgendaItem(id: String) = dao.deleteAgendaItemById(id)

    suspend fun saveAlarm(alarm: AlarmEntity) = dao.upsertAlarm(alarm)

    suspend fun toggleAlarm(alarm: AlarmEntity): AlarmEntity {
        val updated = alarm.copy(enabled = !alarm.enabled)
        dao.upsertAlarm(updated)
        return updated
    }

    suspend fun deleteAlarm(id: String) = dao.deleteAlarmById(id)

    suspend fun saveQuizResult(title: String, score: Int, total: Int, questionsJson: String): QuizResultEntity {
        val entity = QuizResultEntity(
            id = newId(),
            title = title,
            score = score,
            total = total,
            dateMillis = System.currentTimeMillis(),
            questionsJson = questionsJson,
        )
        dao.insertQuizResult(entity)
        markStudyToday()
        return entity
    }

    suspend fun appendChatMessage(role: String, content: String, isOffline: Boolean): ChatMessageEntity {
        val entity = ChatMessageEntity(
            id = newId(),
            role = role,
            content = content,
            isOfflineResponse = isOffline,
            timestamp = System.currentTimeMillis(),
        )
        dao.insertChatMessage(entity)
        return entity
    }

    suspend fun clearChat() = dao.clearChatMessages()

    suspend fun clearSamplePlanning(): UserProfileEntity {
        dao.clearAllSlots()
        dao.clearAllCompletions()
        dao.clearAllAgendaItems()
        dao.clearAllAlarms()
        return updateProfile { it.copy(sampleBannerVisible = false) }
    }

    suspend fun dismissSampleBanner(): UserProfileEntity {
        return updateProfile { it.copy(sampleBannerVisible = false) }
    }

    suspend fun resetPlanningOnly(): UserProfileEntity {
        dao.clearAllSlots()
        dao.clearAllCompletions()
        dao.clearAllAgendaItems()
        dao.clearAllAlarms()
        return updateProfile {
            it.copy(
                name = "",
                weeklyGoalHours = 8.0,
                snoozeMinutes = 5,
                keepScreenOn = false,
                sampleBannerVisible = false,
            )
        }
    }

    companion object {
        fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(12)

        fun computeStreak(studyDays: List<StudyDayEntity>): Int {
            val set = studyDays.mapTo(HashSet()) { it.dateIso }
            var d = LocalDate.now()
            if (!set.contains(d.toString())) {
                d = d.minusDays(1)
            }
            var count = 0
            while (set.contains(d.toString())) {
                count++
                d = d.minusDays(1)
            }
            return count
        }

        fun eventsForDate(
            date: LocalDate,
            slots: List<ScheduleSlotEntity>,
            completions: Set<String>,
            agendaItems: List<AgendaItemEntity>,
            alarms: List<AlarmEntity>,
            subjectsById: Map<String, SubjectEntity>,
        ): List<TimelineEvent> {
            val dateIso = date.toString()
            val dow = date.dayOfWeek.value // 1..7
            val out = mutableListOf<TimelineEvent>()

            slots.filter { it.dayOfWeek == dow }.forEach { s ->
                val subjName = subjectsById[s.subjectId]?.name ?: "Cours"
                val key = "${s.id}@$dateIso"
                out += TimelineEvent(
                    key = "s:${s.id}",
                    id = s.id,
                    refType = "slot",
                    date = date,
                    time = runCatching { LocalTime.parse(s.startTime) }.getOrNull(),
                    endTime = runCatching { LocalTime.parse(s.endTime) }.getOrNull(),
                    kind = s.kind,
                    title = subjName,
                    subjectId = s.subjectId,
                    place = s.place,
                    alarmLeadMinutes = s.alarmLeadMinutes,
                    done = completions.contains(key),
                    completionKey = key,
                )
            }

            agendaItems.filter { it.dateIso == dateIso }.forEach { it ->
                out += TimelineEvent(
                    key = "i:${it.id}",
                    id = it.id,
                    refType = "item",
                    date = date,
                    time = if (it.timeStr.isNotBlank()) runCatching { LocalTime.parse(it.timeStr) }.getOrNull() else null,
                    endTime = null,
                    kind = it.type,
                    title = it.title,
                    subjectId = it.subjectId,
                    place = "",
                    alarmLeadMinutes = if (it.timeStr.isNotBlank()) it.alarmLeadMinutes else null,
                    done = it.done,
                )
            }

            alarms.filter { a ->
                a.enabled && a.daysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.contains(dow)
            }.forEach { a ->
                out += TimelineEvent(
                    key = "a:${a.id}",
                    id = a.id,
                    refType = "alarm",
                    date = date,
                    time = runCatching { LocalTime.parse(a.timeStr) }.getOrNull(),
                    endTime = null,
                    kind = "reveil",
                    title = a.label.ifBlank { "Réveil" },
                    subjectId = "",
                    place = "",
                    alarmLeadMinutes = 0,
                    done = false,
                )
            }

            return out.sortedWith(
                compareBy<TimelineEvent> { it.time != null }
                    .thenBy { it.time ?: LocalTime.MIN }
            )
        }

        fun computeWeekStats(
            slots: List<ScheduleSlotEntity>,
            completions: Set<String>,
            now: LocalDate = LocalDate.now(),
        ): WeekStats {
            val mon = now.with(DayOfWeek.MONDAY)
            var total = 0
            var done = 0
            var count = 0
            var doneCount = 0
            slots.filter { it.kind == "revision" }.forEach { s ->
                val start = runCatching { LocalTime.parse(s.startTime) }.getOrNull() ?: return@forEach
                val end = runCatching { LocalTime.parse(s.endTime) }.getOrNull() ?: return@forEach
                val mins = ChronoUnit.MINUTES.between(start, end).toInt().coerceAtLeast(0)
                val d = mon.plusDays((s.dayOfWeek - 1).toLong())
                total += mins
                count++
                if (completions.contains("${s.id}@$d")) {
                    done += mins
                    doneCount++
                }
            }
            return WeekStats(total, done, count, doneCount)
        }
    }
}
