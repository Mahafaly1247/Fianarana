package com.example.firebase

import com.example.data.AgendaItemEntity
import com.example.data.AlarmEntity
import com.example.data.ChatMessageEntity
import com.example.data.FianaranaRepository
import com.example.data.FlashcardDeckEntity
import com.example.data.FlashcardEntity
import com.example.data.NoteEntity
import com.example.data.QuizResultEntity
import com.example.data.ScheduleSlotEntity
import com.example.data.SlotCompletionEntity
import com.example.data.SubjectEntity
import com.example.data.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data object Synced : SyncStatus
    data class Error(val message: String) : SyncStatus
}

@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val userId: String,
    private val roomRepo: FianaranaRepository,
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val current = auth.currentUser?.uid
        if (current.isNullOrBlank() || current != userId) {
            throw IllegalStateException("L'utilisateur doit être connecté avec Google pour accéder à Firestore.")
        }
        return current
    }

    private fun userDocRef(uid: String = requireUserId()): DocumentReference =
        db.collection("users").document(uid)

    suspend fun bootstrapCloudForUser(): Result<Boolean> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            roomRepo.ensureSeeded()
            val ref = userDocRef(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                uploadRoomSnapshotToCloud(uid)
            }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    private suspend fun uploadRoomSnapshotToCloud(uid: String) {
        val ref = userDocRef(uid)
        val ops = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

        val profile = roomRepo.getProfileOnce() ?: UserProfileEntity(seeded = true)
        ops += ref to FirestoreUserProfile.toCreateMap(uid, profile)

        roomRepo.getAllSubjectsOnce().forEach { s ->
            ops += ref.collection("subjects").document(s.id) to FirestoreSubject.toCreateMap(uid, s)
        }
        roomRepo.getAllNotesOnce().forEach { n ->
            ops += ref.collection("notes").document(n.id) to FirestoreNote.toCreateMap(uid, n)
        }
        val decks = roomRepo.getAllDecksOnce()
        val cardsByDeck = roomRepo.getAllFlashcardsOnce().groupBy { it.deckId }
        decks.forEach { d ->
            val deckRef = ref.collection("decks").document(d.id)
            ops += deckRef to FirestoreDeck.toCreateMap(uid, d)
            cardsByDeck[d.id].orEmpty().forEach { c ->
                ops += deckRef.collection("cards").document(c.id) to FirestoreFlashcard.toCreateMap(uid, c)
            }
        }
        roomRepo.getAllSlotsOnce().forEach { slot ->
            ops += ref.collection("scheduleSlots").document(slot.id) to FirestoreScheduleSlot.toCreateMap(uid, slot)
        }
        roomRepo.getAllCompletionsOnce().forEach { comp ->
            val docId = FirestoreSlotCompletion.docIdForKey(comp.completionKey)
            ops += ref.collection("slotCompletions").document(docId) to FirestoreSlotCompletion.toCreateMap(uid, comp)
        }
        roomRepo.getAllAgendaItemsOnce().forEach { item ->
            ops += ref.collection("agendaItems").document(item.id) to FirestoreAgendaItem.toCreateMap(uid, item)
        }
        roomRepo.getAllAlarmsOnce().forEach { alarm ->
            ops += ref.collection("alarms").document(alarm.id) to FirestoreAlarm.toCreateMap(uid, alarm)
        }
        roomRepo.getAllQuizResultsOnce().forEach { quiz ->
            ops += ref.collection("quizResults").document(quiz.id) to FirestoreQuizResult.toCreateMap(uid, quiz)
        }
        roomRepo.getAllStudyDaysOnce().forEach { day ->
            ops += ref.collection("studyDays").document(day.dateIso) to FirestoreStudyDay.toCreateMap(uid, day.dateIso)
        }
        roomRepo.getAllChatMessagesOnce().forEach { msg ->
            ops += ref.collection("chatMessages").document(msg.id) to FirestoreChatMessage.toCreateMap(uid, msg)
        }

        ops.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (docRef, payload) -> batch.set(docRef, payload) }
            batch.commit().await()
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(path: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw firestoreError ?: error
    }

    fun observeProfileSync(): Flow<UserProfileEntity?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDocRef(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        FirestoreUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toEntity(seeded = true)
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeSubjectsSync(): Flow<List<SubjectEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/subjects"
        emitAll(
            userDocRef(uid).collection("subjects")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreSubject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeNotesSync(): Flow<List<NoteEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notes"
        emitAll(
            userDocRef(uid).collection("notes")
                .orderBy("clientCreatedMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeDecksWithCardsSync(): Flow<Pair<List<FlashcardDeckEntity>, List<FlashcardEntity>>> = flow {
        val uid = requireUserId()
        val decksPath = "users/$uid/decks"
        val userRef = userDocRef(uid)

        emitAll(
            userRef.collection("decks")
                .orderBy("clientCreatedMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreDeck::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .unwrapFirestoreErrors(decksPath)
                .flatMapLatest { decks ->
                    if (decks.isEmpty()) {
                        flowOf(emptyList<FlashcardDeckEntity>() to emptyList())
                    } else {
                        val cardFlows = decks.map { deck ->
                            val cardsPath = "users/$uid/decks/${deck.id}/cards"
                            userRef.collection("decks").document(deck.id).collection("cards")
                                .orderBy("sortOrder", Query.Direction.ASCENDING)
                                .snapshots()
                                .map { snap ->
                                    snap.toObjects(
                                        FirestoreFlashcard::class.java,
                                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                    ).map { it.toEntity() }
                                }
                                .unwrapFirestoreErrors(cardsPath)
                        }
                        combine(cardFlows) { cardLists ->
                            decks to cardLists.flatMap { it }
                        }
                    }
                }
        )
    }

    fun observeSlotsSync(): Flow<List<ScheduleSlotEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/scheduleSlots"
        emitAll(
            userDocRef(uid).collection("scheduleSlots")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreScheduleSlot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                        .sortedWith(compareBy({ it.dayOfWeek }, { it.startTime }))
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeCompletionsSync(): Flow<List<SlotCompletionEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/slotCompletions"
        emitAll(
            userDocRef(uid).collection("slotCompletions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreSlotCompletion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeAgendaItemsSync(): Flow<List<AgendaItemEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/agendaItems"
        emitAll(
            userDocRef(uid).collection("agendaItems")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreAgendaItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                        .sortedWith(compareBy({ it.dateIso }, { it.timeStr }))
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeAlarmsSync(): Flow<List<AlarmEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/alarms"
        emitAll(
            userDocRef(uid).collection("alarms")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreAlarm::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                        .sortedBy { it.timeStr }
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeQuizResultsSync(): Flow<List<QuizResultEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/quizResults"
        emitAll(
            userDocRef(uid).collection("quizResults")
                .orderBy("dateMillis", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreQuizResult::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeStudyDaysSync(): Flow<List<com.example.data.StudyDayEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/studyDays"
        emitAll(
            userDocRef(uid).collection("studyDays")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreStudyDay::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                        .sortedByDescending { it.dateIso }
                }
                .unwrapFirestoreErrors(path)
        )
    }

    fun observeChatMessagesSync(): Flow<List<ChatMessageEntity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chatMessages"
        emitAll(
            userDocRef(uid).collection("chatMessages")
                .orderBy("timestampMillis", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .unwrapFirestoreErrors(path)
        )
    }

    // --- Mutations (all wrapped in try/catch + handleFirestoreError, returning Result<Unit>) ---

    suspend fun syncProfile(profile: UserProfileEntity): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(FirestoreUserProfile.toUpdateMap(profile)).await()
            } else {
                ref.set(FirestoreUserProfile.toCreateMap(uid, profile)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSubject(subject: SubjectEntity): Result<Unit> {
        var docPath = "users/$userId/subjects/${subject.id}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("subjects").document(subject.id)
            docPath = ref.path
            ref.set(FirestoreSubject.toCreateMap(uid, subject)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncNote(note: NoteEntity, isCreate: Boolean): Result<Unit> {
        var docPath = "users/$userId/notes/${note.id}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("notes").document(note.id)
            docPath = ref.path
            if (isCreate) {
                ref.set(FirestoreNote.toCreateMap(uid, note)).await()
            } else {
                val snap = ref.get().await()
                if (snap.exists()) {
                    ref.update(FirestoreNote.toUpdateMap(note)).await()
                } else {
                    ref.set(FirestoreNote.toCreateMap(uid, note)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("notes").document(noteId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncDeckWithCards(deck: FlashcardDeckEntity, cards: List<FlashcardEntity>): Result<Unit> {
        var docPath = "users/$userId/decks/${deck.id}"
        return try {
            val uid = requireUserId()
            val deckRef = userDocRef(uid).collection("decks").document(deck.id)
            docPath = deckRef.path
            val batch = db.batch()
            batch.set(deckRef, FirestoreDeck.toCreateMap(uid, deck))
            cards.forEach { c ->
                val cardRef = deckRef.collection("cards").document(c.id)
                batch.set(cardRef, FirestoreFlashcard.toCreateMap(uid, c))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncCardCreate(card: FlashcardEntity): Result<Unit> {
        var docPath = "users/$userId/decks/${card.deckId}/cards/${card.id}"
        return try {
            val uid = requireUserId()
            val cardRef = userDocRef(uid).collection("decks").document(card.deckId)
                .collection("cards").document(card.id)
            docPath = cardRef.path
            cardRef.set(FirestoreFlashcard.toCreateMap(uid, card)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncCardKnown(deckId: String, cardId: String, known: Boolean): Result<Unit> {
        var docPath = "users/$userId/decks/$deckId/cards/$cardId"
        return try {
            val uid = requireUserId()
            val cardRef = userDocRef(uid).collection("decks").document(deckId)
                .collection("cards").document(cardId)
            docPath = cardRef.path
            cardRef.update(
                mapOf(
                    "known" to known,
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCard(deckId: String, cardId: String): Result<Unit> {
        var docPath = "users/$userId/decks/$deckId/cards/$cardId"
        return try {
            val uid = requireUserId()
            val cardRef = userDocRef(uid).collection("decks").document(deckId)
                .collection("cards").document(cardId)
            docPath = cardRef.path
            cardRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDeck(deckId: String): Result<Unit> {
        var docPath = "users/$userId/decks/$deckId"
        return try {
            val uid = requireUserId()
            val deckRef = userDocRef(uid).collection("decks").document(deckId)
            docPath = deckRef.path
            val cardsSnap = deckRef.collection("cards").get().await()
            val allRefs = cardsSnap.documents.map { it.reference } + deckRef
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSlot(slot: ScheduleSlotEntity): Result<Unit> {
        var docPath = "users/$userId/scheduleSlots/${slot.id}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("scheduleSlots").document(slot.id)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(FirestoreScheduleSlot.toUpdateMap(slot)).await()
            } else {
                ref.set(FirestoreScheduleSlot.toCreateMap(uid, slot)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSlot(slotId: String): Result<Unit> {
        var docPath = "users/$userId/scheduleSlots/$slotId"
        return try {
            val uid = requireUserId()
            val userRef = userDocRef(uid)
            val slotRef = userRef.collection("scheduleSlots").document(slotId)
            docPath = slotRef.path
            val comps = userRef.collection("slotCompletions").get().await()
                .documents.filter { it.id.startsWith("${slotId}_") }
            val batch = db.batch()
            batch.delete(slotRef)
            comps.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSlotCompletion(completionKey: String, done: Boolean, completedAtMillis: Long): Result<Unit> {
        val docId = FirestoreSlotCompletion.docIdForKey(completionKey)
        var docPath = "users/$userId/slotCompletions/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("slotCompletions").document(docId)
            docPath = ref.path
            if (done) {
                ref.set(
                    FirestoreSlotCompletion.toCreateMap(
                        uid,
                        SlotCompletionEntity(completionKey, completedAtMillis)
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (done) OperationType.CREATE else OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncAgendaItem(item: AgendaItemEntity): Result<Unit> {
        var docPath = "users/$userId/agendaItems/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("agendaItems").document(item.id)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(FirestoreAgendaItem.toUpdateMap(item)).await()
            } else {
                ref.set(FirestoreAgendaItem.toCreateMap(uid, item)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAgendaItem(itemId: String): Result<Unit> {
        var docPath = "users/$userId/agendaItems/$itemId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("agendaItems").document(itemId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncAlarm(alarm: AlarmEntity): Result<Unit> {
        var docPath = "users/$userId/alarms/${alarm.id}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("alarms").document(alarm.id)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(FirestoreAlarm.toUpdateMap(alarm)).await()
            } else {
                ref.set(FirestoreAlarm.toCreateMap(uid, alarm)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAlarm(alarmId: String): Result<Unit> {
        var docPath = "users/$userId/alarms/$alarmId"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("alarms").document(alarmId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncQuizResult(result: QuizResultEntity): Result<Unit> {
        var docPath = "users/$userId/quizResults/${result.id}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("quizResults").document(result.id)
            docPath = ref.path
            ref.set(FirestoreQuizResult.toCreateMap(uid, result)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncStudyDay(dateIso: String): Result<Unit> {
        var docPath = "users/$userId/studyDays/$dateIso"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("studyDays").document(dateIso)
            docPath = ref.path
            if (!ref.get().await().exists()) {
                ref.set(FirestoreStudyDay.toCreateMap(uid, dateIso)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncChatMessage(message: ChatMessageEntity): Result<Unit> {
        var docPath = "users/$userId/chatMessages/${message.id}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("chatMessages").document(message.id)
            docPath = ref.path
            ref.set(FirestoreChatMessage.toCreateMap(uid, message)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearChat(): Result<Unit> {
        var docPath = "users/$userId/chatMessages"
        return try {
            val uid = requireUserId()
            val col = userDocRef(uid).collection("chatMessages")
            docPath = col.path
            val docs = col.get().await().documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearPlanning(updatedProfile: UserProfileEntity): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            val userRef = userDocRef(uid)
            docPath = userRef.path
            val deleteRefs = mutableListOf<DocumentReference>()
            listOf("scheduleSlots", "slotCompletions", "agendaItems", "alarms").forEach { sub ->
                userRef.collection(sub).get().await().documents.forEach { deleteRefs += it.reference }
            }
            deleteRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            syncProfile(updatedProfile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
