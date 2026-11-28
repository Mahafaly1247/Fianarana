package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val examName: String = "BEPC",
    val examDateIso: String = "",
    val weeklyGoalHours: Double = 8.0,
    val snoozeMinutes: Int = 5,
    val keepScreenOn: Boolean = false,
    val points: Int = 0,
    val sampleBannerVisible: Boolean = true,
    val seeded: Boolean = false,
)

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorIndex: Int,
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subjectName: String,
    val body: String,
    val createdAt: Long,
    val isExample: Boolean = false,
    val cachedSummary: String? = null,
    val cachedSimpleExplanation: String? = null,
)

@Entity(tableName = "flashcard_decks")
data class FlashcardDeckEntity(
    @PrimaryKey val id: String,
    val title: String,
    val noteId: String = "",
    val isExample: Boolean = false,
    val createdAt: Long,
)

@Entity(
    tableName = "flashcards",
    foreignKeys = [
        ForeignKey(
            entity = FlashcardDeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("deckId")]
)
data class FlashcardEntity(
    @PrimaryKey val id: String,
    val deckId: String,
    val question: String,
    val answer: String,
    val known: Boolean = false,
    val sortOrder: Int = 0,
)

@Entity(tableName = "schedule_slots")
data class ScheduleSlotEntity(
    @PrimaryKey val id: String,
    val dayOfWeek: Int, // 1 = Lundi .. 7 = Dimanche
    val startTime: String, // HH:mm
    val endTime: String,   // HH:mm
    val subjectId: String,
    val kind: String,      // "cours" | "revision"
    val place: String = "",
    val alarmLeadMinutes: Int? = null,
)

@Entity(tableName = "slot_completions")
data class SlotCompletionEntity(
    @PrimaryKey val completionKey: String, // "$slotId@$yyyy-MM-dd"
    val completedAt: Long,
)

@Entity(tableName = "agenda_items")
data class AgendaItemEntity(
    @PrimaryKey val id: String,
    val dateIso: String,   // yyyy-MM-dd
    val timeStr: String,   // HH:mm or ""
    val title: String,
    val subjectId: String, // "" or SubjectEntity.id
    val type: String,      // "devoir" | "examen" | "tache"
    val done: Boolean = false,
    val alarmLeadMinutes: Int? = null,
)

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey val id: String,
    val label: String,
    val timeStr: String, // HH:mm
    val daysCsv: String, // e.g. "1,2,3,4,5"
    val enabled: Boolean = true,
)

@Entity(tableName = "quiz_results")
data class QuizResultEntity(
    @PrimaryKey val id: String,
    val title: String,
    val score: Int,
    val total: Int,
    val dateMillis: Long,
    val questionsJson: String = "",
)

@Entity(tableName = "study_days")
data class StudyDayEntity(
    @PrimaryKey val dateIso: String,
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val role: String, // "user" | "model"
    val content: String,
    val isOfflineResponse: Boolean = false,
    val timestamp: Long,
)
