package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FianaranaDao {
    // Profile
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    // Subjects
    @Query("SELECT * FROM subjects ORDER BY rowid ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: SubjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(subjects: List<SubjectEntity>)

    // Notes (Fiches)
    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    fun observeNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    // Flashcards
    @Query("SELECT * FROM flashcard_decks ORDER BY createdAt DESC")
    fun observeDecks(): Flow<List<FlashcardDeckEntity>>

    @Query("SELECT * FROM flashcards ORDER BY sortOrder ASC")
    fun observeAllFlashcards(): Flow<List<FlashcardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeck(deck: FlashcardDeckEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<FlashcardEntity>)

    @Update
    suspend fun updateCard(card: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: String)

    @Query("DELETE FROM flashcard_decks WHERE id = :deckId")
    suspend fun deleteDeckById(deckId: String)

    @Transaction
    suspend fun insertDeckWithCards(deck: FlashcardDeckEntity, cards: List<FlashcardEntity>) {
        upsertDeck(deck)
        insertCards(cards)
    }

    // Schedule Slots
    @Query("SELECT * FROM schedule_slots ORDER BY dayOfWeek ASC, startTime ASC")
    fun observeSlots(): Flow<List<ScheduleSlotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlot(slot: ScheduleSlotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSlots(slots: List<ScheduleSlotEntity>)

    @Query("DELETE FROM schedule_slots WHERE id = :id")
    suspend fun deleteSlotById(id: String)

    @Query("DELETE FROM schedule_slots")
    suspend fun clearAllSlots()

    // Slot Completions
    @Query("SELECT * FROM slot_completions")
    fun observeCompletions(): Flow<List<SlotCompletionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(completion: SlotCompletionEntity)

    @Query("DELETE FROM slot_completions WHERE completionKey = :key")
    suspend fun deleteCompletionByKey(key: String)

    @Query("DELETE FROM slot_completions WHERE completionKey LIKE :prefix || '%'")
    suspend fun deleteCompletionsForSlot(prefix: String)

    @Query("DELETE FROM slot_completions")
    suspend fun clearAllCompletions()

    // Agenda Items
    @Query("SELECT * FROM agenda_items ORDER BY dateIso ASC, timeStr ASC")
    fun observeAgendaItems(): Flow<List<AgendaItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgendaItem(item: AgendaItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgendaItems(items: List<AgendaItemEntity>)

    @Query("DELETE FROM agenda_items WHERE id = :id")
    suspend fun deleteAgendaItemById(id: String)

    @Query("DELETE FROM agenda_items")
    suspend fun clearAllAgendaItems()

    // Alarms
    @Query("SELECT * FROM alarms ORDER BY timeStr ASC")
    fun observeAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms ORDER BY timeStr ASC")
    suspend fun getAllAlarmsOnce(): List<AlarmEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarm(alarm: AlarmEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarms(alarms: List<AlarmEntity>)

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: String)

    @Query("DELETE FROM alarms")
    suspend fun clearAllAlarms()

    // Quiz Results
    @Query("SELECT * FROM quiz_results ORDER BY dateMillis DESC LIMIT 20")
    fun observeQuizResults(): Flow<List<QuizResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizResult(result: QuizResultEntity)

    // Study Days
    @Query("SELECT * FROM study_days ORDER BY dateIso DESC")
    fun observeStudyDays(): Flow<List<StudyDayEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStudyDay(day: StudyDayEntity)

    // Chat Messages
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(msg: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()

    // One-shot getters & cloud reconciliation helpers
    @Query("SELECT * FROM subjects ORDER BY rowid ASC")
    suspend fun getAllSubjectsOnce(): List<SubjectEntity>

    @Query("SELECT * FROM flashcard_decks ORDER BY createdAt DESC")
    suspend fun getAllDecksOnce(): List<FlashcardDeckEntity>

    @Query("SELECT * FROM flashcards ORDER BY sortOrder ASC")
    suspend fun getAllFlashcardsOnce(): List<FlashcardEntity>

    @Query("SELECT * FROM schedule_slots ORDER BY dayOfWeek ASC, startTime ASC")
    suspend fun getAllSlotsOnce(): List<ScheduleSlotEntity>

    @Query("SELECT * FROM slot_completions")
    suspend fun getAllCompletionsOnce(): List<SlotCompletionEntity>

    @Query("SELECT * FROM agenda_items ORDER BY dateIso ASC, timeStr ASC")
    suspend fun getAllAgendaItemsOnce(): List<AgendaItemEntity>

    @Query("SELECT * FROM quiz_results ORDER BY dateMillis DESC LIMIT 20")
    suspend fun getAllQuizResultsOnce(): List<QuizResultEntity>

    @Query("SELECT * FROM study_days ORDER BY dateIso DESC")
    suspend fun getAllStudyDaysOnce(): List<StudyDayEntity>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    suspend fun getAllChatMessagesOnce(): List<ChatMessageEntity>

    @Query("DELETE FROM subjects")
    suspend fun clearAllSubjects()

    @Query("DELETE FROM notes")
    suspend fun clearAllNotes()

    @Query("DELETE FROM flashcard_decks")
    suspend fun clearAllDecks()

    @Query("DELETE FROM flashcards")
    suspend fun clearAllCards()

    @Query("DELETE FROM quiz_results")
    suspend fun clearAllQuizResults()

    @Query("DELETE FROM study_days")
    suspend fun clearAllStudyDays()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizResults(results: List<QuizResultEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyDays(days: List<StudyDayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessages(messages: List<ChatMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletions(completions: List<SlotCompletionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDecks(decks: List<FlashcardDeckEntity>)

    @Transaction
    suspend fun replaceSubjectsFromCloud(items: List<SubjectEntity>) {
        clearAllSubjects()
        if (items.isNotEmpty()) insertSubjects(items)
    }

    @Transaction
    suspend fun replaceNotesFromCloud(items: List<NoteEntity>) {
        clearAllNotes()
        if (items.isNotEmpty()) insertNotes(items)
    }

    @Transaction
    suspend fun replaceDecksAndCardsFromCloud(
        decks: List<FlashcardDeckEntity>,
        cards: List<FlashcardEntity>,
    ) {
        clearAllCards()
        clearAllDecks()
        if (decks.isNotEmpty()) insertDecks(decks)
        if (cards.isNotEmpty()) insertCards(cards)
    }

    @Transaction
    suspend fun replaceSlotsFromCloud(items: List<ScheduleSlotEntity>) {
        clearAllSlots()
        if (items.isNotEmpty()) insertSlots(items)
    }

    @Transaction
    suspend fun replaceCompletionsFromCloud(items: List<SlotCompletionEntity>) {
        clearAllCompletions()
        if (items.isNotEmpty()) insertCompletions(items)
    }

    @Transaction
    suspend fun replaceAgendaItemsFromCloud(items: List<AgendaItemEntity>) {
        clearAllAgendaItems()
        if (items.isNotEmpty()) insertAgendaItems(items)
    }

    @Transaction
    suspend fun replaceAlarmsFromCloud(items: List<AlarmEntity>) {
        clearAllAlarms()
        if (items.isNotEmpty()) insertAlarms(items)
    }

    @Transaction
    suspend fun replaceQuizResultsFromCloud(items: List<QuizResultEntity>) {
        clearAllQuizResults()
        if (items.isNotEmpty()) insertQuizResults(items)
    }

    @Transaction
    suspend fun replaceStudyDaysFromCloud(items: List<StudyDayEntity>) {
        clearAllStudyDays()
        if (items.isNotEmpty()) insertStudyDays(items)
    }

    @Transaction
    suspend fun replaceChatMessagesFromCloud(items: List<ChatMessageEntity>) {
        clearChatMessages()
        if (items.isNotEmpty()) insertChatMessages(items)
    }
}

