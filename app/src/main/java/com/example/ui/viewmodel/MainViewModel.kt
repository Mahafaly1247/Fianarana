package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiTutorRepository
import com.example.ai.NetworkMonitor
import com.example.ai.OfflineTutorEngine
import com.example.ai.StreamChunkResult
import com.example.alarms.AlarmScheduler
import com.example.alarms.AlarmSoundPlayer
import com.example.data.AgendaItemEntity
import com.example.data.AlarmEntity
import com.example.data.AppDatabase
import com.example.data.ChatMessageEntity
import com.example.data.DeckWithCards
import com.example.data.FianaranaRepository
import com.example.data.FlashcardEntity
import com.example.data.NoteEntity
import com.example.data.QuizQuestion
import com.example.data.QuizResultEntity
import com.example.data.ScheduleSlotEntity
import com.example.data.StudyDayEntity
import com.example.data.SubjectEntity
import com.example.data.TimelineEvent
import com.example.data.UserProfileEntity
import com.example.data.WeekStats
import com.example.firebase.FirestoreSyncRepository
import com.example.firebase.SyncStatus
import com.example.firebase.friendlyFirestoreErrorMessage
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

sealed interface NoteAiUiState {
    data object Idle : NoteAiUiState
    data object Loading : NoteAiUiState
    data class Streaming(val text: String, val isOffline: Boolean) : NoteAiUiState
    data class Success(val text: String, val isOffline: Boolean) : NoteAiUiState
    data class Error(val message: String) : NoteAiUiState
}

data class QuizSession(
    val title: String,
    val questions: List<QuizQuestion>,
    val currentIndex: Int = 0,
    val score: Int = 0,
    val pickedOption: Int? = null,
    val done: Boolean = false,
    val isOffline: Boolean = false,
)

data class FlashcardStudySession(
    val deckId: String,
    val deckTitle: String,
    val cards: List<FlashcardEntity>,
    val position: Int = 0,
    val flipped: Boolean = false,
    val gotCount: Int = 0,
    val done: Boolean = false,
)

data class RingingState(
    val title: String,
    val subtitle: String,
    val timeText: String,
)

data class FianaranaUiState(
    val profile: UserProfileEntity = UserProfileEntity(),
    val subjects: List<SubjectEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val decks: List<DeckWithCards> = emptyList(),
    val slots: List<ScheduleSlotEntity> = emptyList(),
    val completionKeys: Set<String> = emptySet(),
    val agendaItems: List<AgendaItemEntity> = emptyList(),
    val alarms: List<AlarmEntity> = emptyList(),
    val quizResults: List<QuizResultEntity> = emptyList(),
    val studyDays: List<StudyDayEntity> = emptyList(),
    val chatMessages: List<ChatMessageEntity> = emptyList(),
    val isOnline: Boolean = false,
    val forceOfflineMode: Boolean = false,
) {
    val effectiveOffline: Boolean get() = forceOfflineMode || !isOnline
    val subjectsById: Map<String, SubjectEntity> get() = subjects.associateBy { it.id }
    val streak: Int get() = FianaranaRepository.computeStreak(studyDays)
    val weekStats: WeekStats get() = FianaranaRepository.computeWeekStats(slots, completionKeys)
    val unknownCardsCount: Int get() = decks.sumOf { d -> d.cards.count { !it.known } }
}

class MainViewModel(
    application: Application,
    firestore: FirebaseFirestore,
    private val currentUserId: String,
) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "MainViewModel"
        private const val PREF_FIRED = "fianarana_fired_alarms"

        fun factory(
            application: Application,
            firestore: FirebaseFirestore,
            currentUserId: String,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainViewModel(
                    application = application,
                    firestore = firestore,
                    currentUserId = currentUserId,
                )
            }
        }
    }

    private val db = AppDatabase.getInstance(application)
    private val repository = FianaranaRepository(db.fianaranaDao())
    private val firestoreSync = FirestoreSyncRepository(
        db = firestore,
        userId = currentUserId,
        roomRepo = repository,
    )
    private val networkMonitor = NetworkMonitor(application)
    private val geminiRepo = GeminiTutorRepository(networkMonitor)
    private val alarmScheduler = AlarmScheduler(application)
    private val soundPlayer = AlarmSoundPlayer(application)
    private val firedPrefs = application.getSharedPreferences(PREF_FIRED, Context.MODE_PRIVATE)

    private val _forceOfflineMode = MutableStateFlow(false)
    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    val uiState: StateFlow<FianaranaUiState> = combine(
        repository.profile,
        repository.subjects,
        repository.notes,
        repository.decksWithCards,
        repository.slots,
        repository.completions,
        repository.agendaItems,
        repository.alarms,
        repository.quizResults,
        repository.studyDays,
        repository.chatMessages,
        networkMonitor.isOnline,
        _forceOfflineMode,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        FianaranaUiState(
            profile = (values[0] as UserProfileEntity?) ?: UserProfileEntity(),
            subjects = values[1] as List<SubjectEntity>,
            notes = values[2] as List<NoteEntity>,
            decks = values[3] as List<DeckWithCards>,
            slots = values[4] as List<ScheduleSlotEntity>,
            completionKeys = (values[5] as List<com.example.data.SlotCompletionEntity>)
                .mapTo(HashSet()) { it.completionKey },
            agendaItems = values[6] as List<AgendaItemEntity>,
            alarms = values[7] as List<AlarmEntity>,
            quizResults = values[8] as List<QuizResultEntity>,
            studyDays = values[9] as List<StudyDayEntity>,
            chatMessages = values[10] as List<ChatMessageEntity>,
            isOnline = values[11] as Boolean,
            forceOfflineMode = values[12] as Boolean,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FianaranaUiState()
    )

    // Screen/Sub-state flows
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _noteAiState = MutableStateFlow<NoteAiUiState>(NoteAiUiState.Idle)
    val noteAiState: StateFlow<NoteAiUiState> = _noteAiState.asStateFlow()

    private val _isDraftingNote = MutableStateFlow(false)
    val isDraftingNote: StateFlow<Boolean> = _isDraftingNote.asStateFlow()

    private val _isGeneratingDeck = MutableStateFlow(false)
    val isGeneratingDeck: StateFlow<Boolean> = _isGeneratingDeck.asStateFlow()

    private val _isGeneratingQuiz = MutableStateFlow(false)
    val isGeneratingQuiz: StateFlow<Boolean> = _isGeneratingQuiz.asStateFlow()

    private val _chatSelectedNoteId = MutableStateFlow("")
    val chatSelectedNoteId: StateFlow<String> = _chatSelectedNoteId.asStateFlow()

    private val _chatBusy = MutableStateFlow(false)
    val chatBusy: StateFlow<Boolean> = _chatBusy.asStateFlow()

    private val _chatStreamingText = MutableStateFlow("")
    val chatStreamingText: StateFlow<String> = _chatStreamingText.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _quizSession = MutableStateFlow<QuizSession?>(null)
    val quizSession: StateFlow<QuizSession?> = _quizSession.asStateFlow()

    private val _studySession = MutableStateFlow<FlashcardStudySession?>(null)
    val studySession: StateFlow<FlashcardStudySession?> = _studySession.asStateFlow()

    private val _ringingState = MutableStateFlow<RingingState?>(null)
    val ringingState: StateFlow<RingingState?> = _ringingState.asStateFlow()

    private val _clockMinuteTick = MutableStateFlow(System.currentTimeMillis() / 60_000L)
    val clockMinuteTick: StateFlow<Long> = _clockMinuteTick.asStateFlow()

    private var noteAiJob: Job? = null
    private var draftNoteJob: Job? = null
    private var deckGenJob: Job? = null
    private var quizGenJob: Job? = null
    private var chatJob: Job? = null
    private var cloudSyncJob: Job? = null

    private val snoozeQueue = mutableListOf<Pair<Long, RingingState>>()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            startCloudSync()
        }
        viewModelScope.launch {
            combine(
                repository.alarms,
                repository.slots,
                repository.agendaItems,
                repository.subjects,
            ) { alarms, slots, agenda, subjects ->
                Quad(alarms, slots, agenda, subjects.associateBy { it.id })
            }.collect { (alarms, slots, agenda, subjMap) ->
                alarmScheduler.rescheduleAll(alarms, slots, agenda, subjMap)
            }
        }
        startInAppAlarmTicker()
    }

    private fun startCloudSync() {
        if (currentUserId.isBlank()) return
        cloudSyncJob?.cancel()
        cloudSyncJob = viewModelScope.launch {
            _syncStatus.value = SyncStatus.Syncing
            var bootstrapped = firestoreSync.bootstrapCloudForUser()
            if (bootstrapped.isFailure) {
                _syncStatus.value = SyncStatus.Error(
                    friendlyFirestoreErrorMessage(
                        bootstrapped.exceptionOrNull() ?: IllegalStateException("Sync error")
                    )
                )
                // Wait until online before retrying bootstrap so offline local data is preserved
                networkMonitor.isOnline.first { it }
                bootstrapped = firestoreSync.bootstrapCloudForUser()
                if (bootstrapped.isFailure) {
                    _syncStatus.value = SyncStatus.Error(
                        friendlyFirestoreErrorMessage(
                            bootstrapped.exceptionOrNull() ?: IllegalStateException("Sync error")
                        )
                    )
                    return@launch
                }
            }
            _syncStatus.value = SyncStatus.Synced

            launchCloudCollector(firestoreSync.observeProfileSync()) { cloudProfile ->
                if (cloudProfile != null) repository.upsertProfileFromCloud(cloudProfile)
            }
            launchCloudCollector(firestoreSync.observeSubjectsSync()) { items ->
                if (items.isNotEmpty()) repository.replaceSubjectsFromCloud(items)
            }
            launchCloudCollector(firestoreSync.observeNotesSync()) { items ->
                repository.replaceNotesFromCloud(items)
            }
            launchCloudCollector(firestoreSync.observeDecksWithCardsSync()) { (decks, cards) ->
                repository.replaceDecksAndCardsFromCloud(decks, cards)
            }
            launchCloudCollector(firestoreSync.observeSlotsSync()) { items ->
                repository.replaceSlotsFromCloud(items)
            }
            launchCloudCollector(firestoreSync.observeCompletionsSync()) { items ->
                repository.replaceCompletionsFromCloud(items)
            }
            launchCloudCollector(firestoreSync.observeAgendaItemsSync()) { items ->
                repository.replaceAgendaItemsFromCloud(items)
            }
            launchCloudCollector(firestoreSync.observeAlarmsSync()) { items ->
                repository.replaceAlarmsFromCloud(items)
            }
            launchCloudCollector(firestoreSync.observeQuizResultsSync()) { items ->
                repository.replaceQuizResultsFromCloud(items)
            }
            launchCloudCollector(firestoreSync.observeStudyDaysSync()) { items ->
                repository.replaceStudyDaysFromCloud(items)
            }
            launchCloudCollector(firestoreSync.observeChatMessagesSync()) { items ->
                repository.replaceChatMessagesFromCloud(items)
            }
        }
    }

    private fun <T> kotlinx.coroutines.CoroutineScope.launchCloudCollector(
        flow: Flow<T>,
        onEach: suspend (T) -> Unit,
    ) {
        launch {
            flow.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                _syncStatus.value = SyncStatus.Error(friendlyFirestoreErrorMessage(root))
            }.collect { value ->
                onEach(value)
                if (_syncStatus.value !is SyncStatus.Synced) {
                    _syncStatus.value = SyncStatus.Synced
                }
            }
        }
    }

    private fun syncMutation(block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val result = block()
            result.onSuccess {
                _syncStatus.value = SyncStatus.Synced
            }.onFailure { err ->
                _syncStatus.value = SyncStatus.Error(friendlyFirestoreErrorMessage(err))
            }
        }
    }

    suspend fun prepareForSignOut() {
        cloudSyncJob?.cancel()
        cloudSyncJob = null
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private fun startInAppAlarmTicker() {
        viewModelScope.launch {
            while (isActive) {
                val now = LocalDateTime.now()
                val nowMillis = System.currentTimeMillis()
                _clockMinuteTick.value = nowMillis / 60_000L

                val state = uiState.value
                val subjMap = state.subjectsById

                for (offset in 0L..1L) {
                    val d = now.toLocalDate().plusDays(offset)
                    val events = FianaranaRepository.eventsForDate(
                        date = d,
                        slots = state.slots,
                        completions = state.completionKeys,
                        agendaItems = state.agendaItems,
                        alarms = state.alarms,
                        subjectsById = subjMap,
                    )
                    events.forEach { ev ->
                        val lead = ev.alarmLeadMinutes
                        val evTime = ev.time
                        if (lead != null && evTime != null && !ev.done) {
                            val triggerDt = LocalDateTime.of(d, evTime).minusMinutes(lead.toLong())
                            val diffSec = ChronoUnit.SECONDS.between(triggerDt, now)
                            val fireKey = "${d}|${ev.key}|$lead"
                            if (diffSec in 0L..600L && !firedPrefs.getBoolean(fireKey, false)) {
                                firedPrefs.edit().putBoolean(fireKey, true).apply()
                                val sub = when {
                                    ev.kind == "reveil" -> "Il est l'heure de se lever"
                                    lead > 0 -> "Commence dans $lead min · ${ev.time}"
                                    else -> "C'est l'heure · ${ev.time}"
                                }
                                val title = when (ev.kind) {
                                    "revision" -> "Révision · ${ev.title}"
                                    "cours" -> "Cours · ${ev.title}"
                                    "examen" -> "Examen · ${ev.title}"
                                    "devoir" -> "Devoir · ${ev.title}"
                                    else -> ev.title
                                }
                                triggerRing(title, sub)
                            }
                        }
                    }
                }

                // Check snoozes
                val dueIdx = snoozeQueue.indexOfFirst { it.first <= nowMillis }
                if (dueIdx >= 0) {
                    val (_, r) = snoozeQueue.removeAt(dueIdx)
                    triggerRing(r.title, r.subtitle)
                }

                delay(1_000L)
            }
        }
    }

    fun triggerRing(title: String, subtitle: String) {
        val nowTime = LocalTime.now()
        val timeText = String.format("%02d:%02d", nowTime.hour, nowTime.minute)
        _ringingState.value = RingingState(title = title, subtitle = subtitle, timeText = timeText)
        soundPlayer.startRinging()
    }

    fun stopRinging() {
        soundPlayer.stopRinging()
        _ringingState.value = null
    }

    fun snoozeRinging() {
        val current = _ringingState.value ?: return
        val mins = uiState.value.profile.snoozeMinutes.coerceAtLeast(1)
        soundPlayer.stopRinging()
        _ringingState.value = null
        snoozeQueue += (System.currentTimeMillis() + mins * 60_000L) to current
        alarmScheduler.scheduleSnooze(current.title, current.subtitle, mins)
        showToast("Répétition programmée dans $mins min")
    }

    fun testAlarmSound() {
        soundPlayer.playTestChime()
        showToast("Son d'alarme testé")
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun toggleForceOffline() {
        _forceOfflineMode.value = !_forceOfflineMode.value
    }

    // Profile & settings
    fun updateExam(name: String, dateIso: String) {
        viewModelScope.launch {
            val updated = repository.updateProfile {
                it.copy(
                    examName = name.trim().ifBlank { "BEPC" }.take(60),
                    examDateIso = dateIso.take(20),
                )
            }
            syncMutation { firestoreSync.syncProfile(updated) }
        }
    }

    fun updateUserName(name: String) {
        viewModelScope.launch {
            val updated = repository.updateProfile { it.copy(name = name.trim().take(80)) }
            syncMutation { firestoreSync.syncProfile(updated) }
        }
    }

    fun updateWeeklyGoal(hours: Double) {
        val clamped = hours.coerceIn(1.0, 80.0)
        viewModelScope.launch {
            val updated = repository.updateProfile { it.copy(weeklyGoalHours = clamped) }
            syncMutation { firestoreSync.syncProfile(updated) }
        }
    }

    fun updateSnoozeMinutes(minutes: Int) {
        viewModelScope.launch {
            val updated = repository.updateProfile { it.copy(snoozeMinutes = minutes.coerceIn(1, 60)) }
            syncMutation { firestoreSync.syncProfile(updated) }
        }
    }

    fun toggleKeepScreenOn() {
        viewModelScope.launch {
            val updated = repository.updateProfile { it.copy(keepScreenOn = !it.keepScreenOn) }
            syncMutation { firestoreSync.syncProfile(updated) }
        }
    }

    fun clearSamplePlanning() {
        viewModelScope.launch {
            val updated = repository.clearSamplePlanning()
            showToast("Exemples de planning effacés")
            syncMutation { firestoreSync.clearPlanning(updated) }
        }
    }

    fun keepSamplePlanning() {
        viewModelScope.launch {
            val updated = repository.dismissSampleBanner()
            syncMutation { firestoreSync.syncProfile(updated) }
        }
    }

    fun resetPlanningOnly() {
        viewModelScope.launch {
            val updated = repository.resetPlanningOnly()
            firedPrefs.edit().clear().apply()
            showToast("Emploi du temps, agenda et alarmes réinitialisés")
            syncMutation { firestoreSync.clearPlanning(updated) }
        }
    }

    // Subjects
    suspend fun createSubject(name: String): SubjectEntity {
        val subject = repository.addSubject(name, uiState.value.subjects.size)
        syncMutation { firestoreSync.syncSubject(subject) }
        return subject
    }

    // Schedule & Agenda & Alarms
    fun toggleSlotDone(event: TimelineEvent) {
        viewModelScope.launch {
            val (nowDone, completedAtMillis, updatedProfile) =
                repository.toggleSlotCompletion(event.completionKey, event.done)
            val todayIso = LocalDate.now().toString()
            syncMutation {
                val compRes = firestoreSync.syncSlotCompletion(event.completionKey, nowDone, completedAtMillis)
                if (nowDone) {
                    firestoreSync.syncStudyDay(todayIso)
                    if (updatedProfile != null) {
                        firestoreSync.syncProfile(updatedProfile)
                    }
                }
                compRes
            }
        }
    }

    fun saveSlot(
        existingId: String?,
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
        subjectId: String,
        kind: String,
        place: String,
        alarmLeadMinutes: Int?,
    ) {
        viewModelScope.launch {
            val slot = ScheduleSlotEntity(
                id = existingId ?: FianaranaRepository.newId(),
                dayOfWeek = dayOfWeek.coerceIn(1, 7),
                startTime = startTime,
                endTime = endTime,
                subjectId = subjectId,
                kind = if (kind == "revision") "revision" else "cours",
                place = place.trim().take(100),
                alarmLeadMinutes = alarmLeadMinutes?.coerceIn(0, 1440),
            )
            repository.saveSlot(slot)
            showToast("Créneau enregistré")
            syncMutation { firestoreSync.syncSlot(slot) }
        }
    }

    fun deleteSlot(id: String) {
        viewModelScope.launch {
            repository.deleteSlot(id)
            showToast("Créneau supprimé")
            syncMutation { firestoreSync.deleteSlot(id) }
        }
    }

    fun toggleAgendaItemDone(item: AgendaItemEntity) {
        viewModelScope.launch {
            val (updated, updatedProfile) = repository.toggleAgendaItemDone(item)
            val todayIso = LocalDate.now().toString()
            syncMutation {
                val res = firestoreSync.syncAgendaItem(updated)
                if (updated.done) {
                    firestoreSync.syncStudyDay(todayIso)
                    if (updatedProfile != null) firestoreSync.syncProfile(updatedProfile)
                }
                res
            }
        }
    }

    fun saveAgendaItem(
        existingId: String?,
        title: String,
        dateIso: String,
        timeStr: String,
        type: String,
        subjectId: String,
        alarmLeadMinutes: Int?,
        existingDone: Boolean = false,
    ) {
        viewModelScope.launch {
            val item = AgendaItemEntity(
                id = existingId ?: FianaranaRepository.newId(),
                dateIso = dateIso,
                timeStr = timeStr,
                title = title.trim().ifBlank { "Tâche" }.take(200),
                subjectId = subjectId,
                type = if (type in listOf("devoir", "examen", "tache")) type else "tache",
                done = existingDone,
                alarmLeadMinutes = if (timeStr.isNotBlank()) alarmLeadMinutes?.coerceIn(0, 1440) else null,
            )
            repository.saveAgendaItem(item)
            showToast("Élément enregistré")
            syncMutation { firestoreSync.syncAgendaItem(item) }
        }
    }

    fun deleteAgendaItem(id: String) {
        viewModelScope.launch {
            repository.deleteAgendaItem(id)
            showToast("Élément supprimé")
            syncMutation { firestoreSync.deleteAgendaItem(id) }
        }
    }

    fun saveAlarm(
        existingId: String?,
        label: String,
        timeStr: String,
        days: Set<Int>,
        enabled: Boolean = true,
    ) {
        viewModelScope.launch {
            val alarm = AlarmEntity(
                id = existingId ?: FianaranaRepository.newId(),
                label = label.trim().ifBlank { "Réveil" }.take(100),
                timeStr = timeStr,
                daysCsv = days.sorted().joinToString(","),
                enabled = enabled,
            )
            repository.saveAlarm(alarm)
            showToast("Réveil enregistré")
            syncMutation { firestoreSync.syncAlarm(alarm) }
        }
    }

    fun toggleAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val updated = repository.toggleAlarm(alarm)
            syncMutation { firestoreSync.syncAlarm(updated) }
        }
    }

    fun deleteAlarm(id: String) {
        viewModelScope.launch {
            repository.deleteAlarm(id)
            showToast("Réveil supprimé")
            syncMutation { firestoreSync.deleteAlarm(id) }
        }
    }

    // Notes (Fiches)
    fun resetNoteAiState() {
        noteAiJob?.cancel()
        _noteAiState.value = NoteAiUiState.Idle
    }

    fun summarizeNote(note: NoteEntity) {
        noteAiJob?.cancel()
        val offline = uiState.value.effectiveOffline
        if (offline && !note.cachedSummary.isNullOrBlank()) {
            _noteAiState.value = NoteAiUiState.Success(note.cachedSummary, isOffline = true)
            return
        }
        noteAiJob = viewModelScope.launch {
            _noteAiState.value = NoteAiUiState.Loading
            try {
                geminiRepo.streamNoteSummary(note, forceOffline = uiState.value.forceOfflineMode)
                    .collect { chunk ->
                        when (chunk) {
                            is StreamChunkResult.Partial ->
                                _noteAiState.value = NoteAiUiState.Streaming(chunk.text, chunk.isOffline)
                            is StreamChunkResult.Completed -> {
                                _noteAiState.value = NoteAiUiState.Success(chunk.text, chunk.isOffline)
                                if (!chunk.isOffline) {
                                    val updated = repository.cacheNoteAiResult(note.id, summary = chunk.text)
                                    if (updated != null) {
                                        syncMutation { firestoreSync.syncNote(updated, isCreate = false) }
                                    }
                                }
                            }
                        }
                    }
            } catch (e: CancellationException) {
                _noteAiState.value = NoteAiUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "summarizeNote failed", e)
                _noteAiState.value = NoteAiUiState.Error(e.localizedMessage ?: "Erreur lors du résumé.")
            }
        }
    }

    fun explainNoteSimply(note: NoteEntity) {
        noteAiJob?.cancel()
        val offline = uiState.value.effectiveOffline
        if (offline && !note.cachedSimpleExplanation.isNullOrBlank()) {
            _noteAiState.value = NoteAiUiState.Success(note.cachedSimpleExplanation, isOffline = true)
            return
        }
        noteAiJob = viewModelScope.launch {
            _noteAiState.value = NoteAiUiState.Loading
            try {
                geminiRepo.streamSimpleExplanation(note, forceOffline = uiState.value.forceOfflineMode)
                    .collect { chunk ->
                        when (chunk) {
                            is StreamChunkResult.Partial ->
                                _noteAiState.value = NoteAiUiState.Streaming(chunk.text, chunk.isOffline)
                            is StreamChunkResult.Completed -> {
                                _noteAiState.value = NoteAiUiState.Success(chunk.text, chunk.isOffline)
                                if (!chunk.isOffline) {
                                    val updated = repository.cacheNoteAiResult(note.id, simple = chunk.text)
                                    if (updated != null) {
                                        syncMutation { firestoreSync.syncNote(updated, isCreate = false) }
                                    }
                                }
                            }
                        }
                    }
            } catch (e: CancellationException) {
                _noteAiState.value = NoteAiUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "explainNoteSimply failed", e)
                _noteAiState.value = NoteAiUiState.Error(e.localizedMessage ?: "Erreur lors de l'explication.")
            }
        }
    }

    fun draftNoteWithAi(
        title: String,
        subject: String,
        existingBody: String,
        onUpdateBody: (String) -> Unit,
    ) {
        if (title.isBlank()) {
            showToast("Écris d'abord un titre pour ta fiche.")
            return
        }
        if (_isDraftingNote.value) {
            draftNoteJob?.cancel()
            _isDraftingNote.value = false
            return
        }
        draftNoteJob = viewModelScope.launch {
            _isDraftingNote.value = true
            try {
                geminiRepo.streamDraftNote(
                    title = title,
                    subject = subject,
                    existingBody = existingBody,
                    forceOffline = uiState.value.forceOfflineMode,
                ).collect { chunk ->
                    when (chunk) {
                        is StreamChunkResult.Partial -> onUpdateBody(chunk.text)
                        is StreamChunkResult.Completed -> {
                            onUpdateBody(chunk.text)
                            if (chunk.isOffline) {
                                showToast("Plan hors ligne généré")
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "draftNoteWithAi failed", e)
                showToast(e.localizedMessage ?: "Impossible de rédiger la fiche.")
            } finally {
                _isDraftingNote.value = false
            }
        }
    }

    fun saveNote(id: String?, title: String, subject: String, body: String) {
        viewModelScope.launch {
            val (saved, isNew) = repository.saveNote(
                id = id,
                title = title.ifBlank { "Sans titre" }.take(200),
                subjectName = subject.take(80),
                body = body.take(50000),
            )
            showToast("Fiche enregistrée")
            val todayIso = LocalDate.now().toString()
            val latestProfile = if (isNew) repository.getProfileOnce() else null
            syncMutation {
                val res = firestoreSync.syncNote(saved, isCreate = isNew)
                if (isNew) {
                    firestoreSync.syncStudyDay(todayIso)
                    if (latestProfile != null) firestoreSync.syncProfile(latestProfile)
                }
                res
            }
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            repository.deleteNote(id)
            if (_chatSelectedNoteId.value == id) _chatSelectedNoteId.value = ""
            showToast("Fiche supprimée")
            syncMutation { firestoreSync.deleteNote(id) }
        }
    }

    // Flashcards
    fun generateFlashcardsFromNote(note: NoteEntity, onDone: () -> Unit) {
        generateFlashcards(
            deckTitle = note.title,
            sourceText = "« ${note.title} » (${note.subjectName})\n\n${note.body}",
            count = 8,
            noteId = note.id,
            onDone = onDone,
        )
    }

    fun generateFlashcards(
        deckTitle: String,
        sourceText: String,
        count: Int,
        noteId: String = "",
        onDone: () -> Unit = {},
    ) {
        if (_isGeneratingDeck.value) {
            deckGenJob?.cancel()
            _isGeneratingDeck.value = false
            return
        }
        deckGenJob = viewModelScope.launch {
            _isGeneratingDeck.value = true
            try {
                val res = geminiRepo.generateFlashcards(
                    sourceText = sourceText,
                    allNotes = uiState.value.notes,
                    count = count,
                    forceOffline = uiState.value.forceOfflineMode,
                )
                val (deck, cards) = repository.createDeck(deckTitle, res.cards, noteId)
                val suffix = if (res.isOffline) " (hors ligne)" else " avec Gemini"
                showToast("${res.cards.size} cartes créées$suffix")
                syncMutation { firestoreSync.syncDeckWithCards(deck, cards) }
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "generateFlashcards failed", e)
                showToast(e.localizedMessage ?: "Impossible de créer les cartes.")
            } finally {
                _isGeneratingDeck.value = false
            }
        }
    }

    fun createEmptyDeck(title: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val (deck, cards) = repository.createDeck(title, emptyList())
            syncMutation { firestoreSync.syncDeckWithCards(deck, cards) }
            onCreated(deck.id)
        }
    }

    fun addCardToDeck(deckId: String, question: String, answer: String, nextOrder: Int) {
        viewModelScope.launch {
            val card = repository.addCardToDeck(deckId, question, answer, nextOrder)
            syncMutation { firestoreSync.syncCardCreate(card) }
        }
    }

    fun deleteCard(cardId: String) {
        viewModelScope.launch {
            val deckId = uiState.value.decks
                .firstOrNull { deck -> deck.cards.any { it.id == cardId } }?.deck?.id
                ?: repository.getAllFlashcardsOnce().firstOrNull { it.id == cardId }?.deckId
            repository.deleteCard(cardId)
            if (deckId != null) {
                syncMutation { firestoreSync.deleteCard(deckId, cardId) }
            }
        }
    }

    fun deleteDeck(deckId: String) {
        viewModelScope.launch {
            repository.deleteDeck(deckId)
            showToast("Paquet supprimé")
            syncMutation { firestoreSync.deleteDeck(deckId) }
        }
    }

    fun startFlashcardStudy(deckWithCards: DeckWithCards) {
        val unknown = deckWithCards.cards.filter { !it.known }
        val pool = (if (unknown.isNotEmpty()) unknown else deckWithCards.cards).shuffled()
        _studySession.value = FlashcardStudySession(
            deckId = deckWithCards.deck.id,
            deckTitle = deckWithCards.deck.title,
            cards = pool,
        )
    }

    fun flipStudyCard() {
        _studySession.value = _studySession.value?.let { it.copy(flipped = !it.flipped) }
    }

    fun answerStudyCard(known: Boolean) {
        val session = _studySession.value ?: return
        val card = session.cards.getOrNull(session.position) ?: return
        viewModelScope.launch {
            val updatedProfile = repository.setCardKnown(card, known)
            val nextPos = session.position + 1
            val done = nextPos >= session.cards.size
            val todayIso = if (done) repository.markStudyToday() else null
            _studySession.value = session.copy(
                position = nextPos,
                flipped = false,
                gotCount = if (known) session.gotCount + 1 else session.gotCount,
                done = done,
            )
            syncMutation {
                val res = firestoreSync.syncCardKnown(card.deckId, card.id, known)
                if (updatedProfile != null) firestoreSync.syncProfile(updatedProfile)
                if (todayIso != null) firestoreSync.syncStudyDay(todayIso)
                res
            }
        }
    }

    fun closeStudySession() {
        _studySession.value = null
    }

    // Quizzes
    fun generateQuizFromNote(note: NoteEntity, onStarted: () -> Unit) {
        generateQuiz(
            title = note.title,
            sourceText = "« ${note.title} » (${note.subjectName})\n\n${note.body}",
            count = 5,
            onStarted = onStarted,
        )
    }

    fun generateQuiz(title: String, sourceText: String, count: Int, onStarted: () -> Unit = {}) {
        if (_isGeneratingQuiz.value) {
            quizGenJob?.cancel()
            _isGeneratingQuiz.value = false
            return
        }
        quizGenJob = viewModelScope.launch {
            _isGeneratingQuiz.value = true
            try {
                val res = geminiRepo.generateQuiz(
                    sourceText = sourceText,
                    count = count,
                    forceOffline = uiState.value.forceOfflineMode,
                )
                _quizSession.value = QuizSession(
                    title = title,
                    questions = res.questions,
                    isOffline = res.isOffline,
                )
                onStarted()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "generateQuiz failed", e)
                showToast(e.localizedMessage ?: "Impossible de créer le quiz.")
            } finally {
                _isGeneratingQuiz.value = false
            }
        }
    }

    fun startSampleQuiz() {
        _quizSession.value = QuizSession(
            title = "Pythagore (exemple hors ligne)",
            questions = OfflineTutorEngine.sampleOfflineQuiz(),
            isOffline = true,
        )
    }

    fun replaySavedQuiz(result: QuizResultEntity) {
        val questions = geminiRepo.deserializeQuiz(result.questionsJson)
        if (questions.isEmpty()) {
            showToast("Ce quiz ne contient pas de questions sauvegardées.")
            return
        }
        _quizSession.value = QuizSession(
            title = result.title,
            questions = questions,
            isOffline = true,
        )
    }

    fun pickQuizOption(optionIdx: Int) {
        val s = _quizSession.value ?: return
        if (s.pickedOption != null || s.done) return
        val q = s.questions.getOrNull(s.currentIndex) ?: return
        val isCorrect = optionIdx == q.answerIndex
        if (isCorrect) {
            viewModelScope.launch {
                val updated = repository.addPoints(5)
                syncMutation { firestoreSync.syncProfile(updated) }
            }
        }
        _quizSession.value = s.copy(
            pickedOption = optionIdx,
            score = if (isCorrect) s.score + 1 else s.score,
        )
    }

    fun nextQuizQuestion() {
        val s = _quizSession.value ?: return
        val nextIdx = s.currentIndex + 1
        if (nextIdx >= s.questions.size) {
            _quizSession.value = s.copy(done = true, pickedOption = null)
            viewModelScope.launch {
                val entity = repository.saveQuizResult(
                    title = s.title,
                    score = s.score,
                    total = s.questions.size.coerceAtLeast(1),
                    questionsJson = geminiRepo.serializeQuiz(s.questions),
                )
                val todayIso = LocalDate.now().toString()
                syncMutation {
                    val res = firestoreSync.syncQuizResult(entity)
                    firestoreSync.syncStudyDay(todayIso)
                    res
                }
            }
        } else {
            _quizSession.value = s.copy(currentIndex = nextIdx, pickedOption = null)
        }
    }

    fun restartCurrentQuiz() {
        val s = _quizSession.value ?: return
        _quizSession.value = QuizSession(
            title = s.title,
            questions = s.questions.shuffled(),
            isOffline = s.isOffline,
        )
    }

    fun closeQuizSession() {
        _quizSession.value = null
    }

    // Tutor Chat (Gemini + Offline)
    fun selectChatNote(noteId: String) {
        _chatSelectedNoteId.value = noteId
    }

    fun sendTutorMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _chatBusy.value) return
        _chatError.value = null

        val state = uiState.value
        val selectedNote = state.notes.firstOrNull { it.id == _chatSelectedNoteId.value }

        chatJob = viewModelScope.launch {
            _chatBusy.value = true
            _chatStreamingText.value = ""
            val userMsg = repository.appendChatMessage(role = "user", content = trimmed, isOffline = false)
            val todayIso = repository.markStudyToday()
            syncMutation {
                firestoreSync.syncStudyDay(todayIso)
                firestoreSync.syncChatMessage(userMsg)
            }

            try {
                geminiRepo.streamChat(
                    userMessage = trimmed,
                    history = state.chatMessages,
                    allNotes = state.notes,
                    selectedNote = selectedNote,
                    forceOffline = state.forceOfflineMode,
                ).collect { chunk ->
                    when (chunk) {
                        is StreamChunkResult.Partial -> _chatStreamingText.value = chunk.text
                        is StreamChunkResult.Completed -> {
                            _chatStreamingText.value = ""
                            val modelMsg = repository.appendChatMessage(
                                role = "model",
                                content = chunk.text,
                                isOffline = chunk.isOffline,
                            )
                            syncMutation { firestoreSync.syncChatMessage(modelMsg) }
                            if (chunk.isOffline && state.isOnline && !state.forceOfflineMode) {
                                showToast("Connexion lente ou coupée : réponse hors ligne affichée")
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                val partial = _chatStreamingText.value.trim()
                if (partial.isNotEmpty()) {
                    val partialMsg = repository.appendChatMessage("model", partial, isOffline = false)
                    syncMutation { firestoreSync.syncChatMessage(partialMsg) }
                }
                _chatStreamingText.value = ""
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor chat failed", e)
                _chatStreamingText.value = ""
                _chatError.value = e.localizedMessage ?: "Problème de connexion avec Gemini."
            } finally {
                _chatBusy.value = false
            }
        }
    }

    fun stopTutorGeneration() {
        chatJob?.cancel()
    }

    fun clearTutorChat() {
        if (_chatBusy.value) return
        viewModelScope.launch {
            repository.clearChat()
            _chatError.value = null
            syncMutation { firestoreSync.clearChat() }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cloudSyncJob?.cancel()
        soundPlayer.stopRinging()
        networkMonitor.unregister()
    }
}
