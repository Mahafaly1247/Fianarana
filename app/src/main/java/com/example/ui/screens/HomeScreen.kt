package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FianaranaRepository
import com.example.data.NoteEntity
import com.example.data.TimelineEvent
import com.example.ui.components.DateFormatters
import com.example.ui.components.SeyesPaperCard
import com.example.ui.components.TimelineEventRow
import com.example.ui.theme.LocalFianaranaColors
import com.example.ui.viewmodel.FianaranaUiState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: FianaranaUiState,
    clockMinuteTick: Long,
    onToggleSlotDone: (TimelineEvent) -> Unit,
    onToggleAgendaDone: (String) -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onNewNote: () -> Unit,
    onOpenCards: () -> Unit,
    onOpenQuiz: () -> Unit,
    onOpenTutor: () -> Unit,
    onOpenPlanning: () -> Unit,
    onUpdateExam: (String, String) -> Unit,
    onClearSample: () -> Unit,
    onKeepSample: () -> Unit,
) {
    val extra = LocalFianaranaColors.current
    val now = remember(clockMinuteTick) { LocalDateTime.now() }
    val today = now.toLocalDate()
    val nowTime = now.toLocalTime()
    val subjectsById = state.subjectsById

    val todayEvents = remember(today, state.slots, state.completionKeys, state.agendaItems, state.alarms, subjectsById) {
        FianaranaRepository.eventsForDate(
            date = today,
            slots = state.slots,
            completions = state.completionKeys,
            agendaItems = state.agendaItems,
            alarms = state.alarms,
            subjectsById = subjectsById,
        )
    }

    val currentEvent = remember(todayEvents, nowTime) {
        todayEvents.firstOrNull { ev ->
            val st = ev.time
            val en = ev.endTime
            st != null && en != null && !nowTime.isBefore(st) && nowTime.isBefore(en)
        }
    }

    val nextEvent = remember(today, now, state.slots, state.completionKeys, state.agendaItems, state.alarms, subjectsById) {
        var found: TimelineEvent? = null
        for (offset in 0L..7L) {
            val d = today.plusDays(offset)
            val evs = FianaranaRepository.eventsForDate(
                date = d,
                slots = state.slots,
                completions = state.completionKeys,
                agendaItems = state.agendaItems,
                alarms = state.alarms,
                subjectsById = subjectsById,
            )
            found = evs.firstOrNull { ev ->
                val t = ev.time ?: return@firstOrNull false
                val dt = LocalDateTime.of(d, t)
                dt.isAfter(now) && !ev.done && ev.kind != "tache"
            }
            if (found != null) break
        }
        found
    }

    val studySet = remember(state.studyDays) { state.studyDays.mapTo(HashSet()) { it.dateIso } }
    val recentNotes = remember(state.notes) { state.notes.sortedByDescending { it.createdAt }.take(3) }

    val nextAgendaExam = remember(state.agendaItems, today) {
        state.agendaItems
            .filter { it.type == "examen" && !it.done && it.dateIso >= today.toString() }
            .sortedWith(compareBy({ it.dateIso }, { it.timeStr }))
            .firstOrNull()
    }

    var showExamDatePicker by remember { mutableStateOf(false) }

    if (showExamDatePicker) {
        val initialMillis = runCatching {
            LocalDate.parse(state.profile.examDateIso)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }.getOrNull() ?: System.currentTimeMillis()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showExamDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val ms = pickerState.selectedDateMillis
                    if (ms != null) {
                        val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        onUpdateExam(state.profile.examName, picked.toString())
                    }
                    showExamDatePicker = false
                }) { Text("Valider") }
            },
            dismissButton = {
                TextButton(onClick = { showExamDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Seyès Hero Card (Carnet de révision + Fianarana greeting)
        item {
            val greet = (if (now.hour < 18) "Bonjour" else "Bonsoir") +
                if (state.profile.name.isNotBlank()) " ${state.profile.name}" else ""
            SeyesPaperCard {
                Text(
                    text = DateFormatters.longDate(today).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = greet,
                    style = MaterialTheme.typography.headlineLarge,
                    color = extra.cobaltInk,
                )
                if (currentEvent != null && currentEvent.endTime != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(extra.highlighter)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "EN CE MOMENT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatEventHeadline(currentEvent),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "jusqu'à ${DateFormatters.formatTime(currentEvent.endTime)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                if (nextEvent != null && nextEvent.time != null) {
                    val nextDt = LocalDateTime.of(nextEvent.date, nextEvent.time)
                    val minsUntil = ChronoUnit.MINUTES.between(now, nextDt).coerceAtLeast(0)
                    val bgColor = if (currentEvent == null) extra.highlighter else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgColor)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "PROCHAIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatEventHeadline(nextEvent),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "${DateFormatters.formatUntilMinutes(minsUntil)} · ${DateFormatters.relativeDay(nextEvent.date, today)} ${DateFormatters.formatTime(nextEvent.time)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                } else if (currentEvent == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(extra.highlighter)
                            .clickable(onClick = onOpenPlanning)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "PROCHAIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Rien de planifié",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Appuie pour ajouter un créneau dans Planning.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }

        // Sample banner
        if (state.profile.sampleBannerVisible) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extra.line),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Exemple de programme : fiches de Madagascar, cartes Pythagore et emploi du temps prérempli.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onClearSample,
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            ) {
                                Text("Effacer le planning d'exemple")
                            }
                            OutlinedButton(
                                onClick = onKeepSample,
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            ) {
                                Text("Garder")
                            }
                        }
                    }
                }
            }
        }

        // 2. Weekly Revision Progress + 7-Day Streak Card
        item {
            val ws = state.weekStats
            val goalMinutes = (state.profile.weeklyGoalHours * 60).toInt().coerceAtLeast(60)
            val progress = (ws.doneMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
            val monday = today.with(DayOfWeek.MONDAY)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.line),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = DateFormatters.formatDurationMinutes(ws.doneMinutes),
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            Text(
                                text = "sur ${DateFormatters.formatDurationMinutes(goalMinutes)} visées · ${ws.doneSessions}/${ws.totalSessions} séances",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${state.streak}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = extra.gold,
                            )
                            Text(
                                text = if (state.streak > 1) "jours de suite" else "jour de suite",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = extra.surfaceElevated,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (i in 0..6) {
                            val d = monday.plusDays(i.toLong())
                            val studied = studySet.contains(d.toString())
                            val isToday = d == today
                            val isFuture = d.isAfter(today)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            studied -> MaterialTheme.colorScheme.primary
                                            else -> extra.surfaceElevated
                                        }
                                    )
                                    .then(
                                        if (isToday) Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(10.dp)
                                        ) else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (studied) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "${DateFormatters.frenchDays[i]} révisé",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(
                                        text = DateFormatters.frenchDaysLetter[i],
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                            alpha = if (isFuture) 0.5f else 1f
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMini("${state.notes.size}", if (state.notes.size > 1) "fiches" else "fiche")
                        StatMini("${state.unknownCardsCount}", "cartes à revoir")
                        StatMini("${state.quizResults.size}", "quiz faits")
                    }
                }
            }
        }

        // 3. Mon Examen Countdown (J-N)
        item {
            val examOptions = listOf("CEPE", "BEPC", "Baccalauréat", "Autre")
            var expanded by remember { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.line),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mon examen", style = MaterialTheme.typography.titleMedium)
                        val daysLeft = runCatching {
                            ChronoUnit.DAYS.between(today, LocalDate.parse(state.profile.examDateIso))
                        }.getOrNull()
                        if (daysLeft != null && daysLeft >= 0) {
                            Text(
                                text = "J-$daysLeft",
                                style = MaterialTheme.typography.headlineMedium,
                                color = extra.seyesMargin,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = state.profile.examName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Examen") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth(),
                                singleLine = true,
                            )
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                examOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            expanded = false
                                            onUpdateExam(option, state.profile.examDateIso)
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showExamDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 56.dp)
                                .testTag("exam_date_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.profile.examDateIso.isNotBlank()) {
                                    runCatching {
                                        DateFormatters.longDate(LocalDate.parse(state.profile.examDateIso))
                                    }.getOrDefault(state.profile.examDateIso)
                                } else {
                                    "Choisir date"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (nextAgendaExam != null) {
                        val examDate = runCatching { LocalDate.parse(nextAgendaExam.dateIso) }.getOrNull()
                        val diff = examDate?.let { ChronoUnit.DAYS.between(today, it) }
                        if (diff != null && diff >= 0) {
                            Text(
                                text = "Prochain contrôle dans l'Agenda : ${nextAgendaExam.title} (J-$diff)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // 4. Today's Timeline
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Aujourd'hui", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${todayEvents.size} élément" + if (todayEvents.size > 1) "s" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (todayEvents.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, extra.line, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Rien de prévu aujourd'hui. Ajoute un créneau ou un devoir dans Planning.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(todayEvents, key = { it.key }) { ev ->
                TimelineEventRow(
                    event = ev,
                    subject = subjectsById[ev.subjectId],
                    onClick = onOpenPlanning,
                    onToggleDone = {
                        when (ev.refType) {
                            "slot" -> onToggleSlotDone(ev)
                            "item" -> onToggleAgendaDone(ev.id)
                        }
                    }
                )
            }
        }

        // 5. Quick Actions
        item {
            Text("Actions rapides", style = MaterialTheme.typography.titleLarge)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickActionRow(
                    icon = Icons.Filled.EditNote,
                    title = "Écrire une fiche",
                    subtitle = "Tes notes de cours, rangées par matière",
                    testTag = "quick_new_note",
                    onClick = onNewNote
                )
                QuickActionRow(
                    icon = Icons.Filled.Style,
                    title = "Cartes mémoire",
                    subtitle = "Créées par Gemini ou hors ligne",
                    testTag = "quick_cards",
                    onClick = onOpenCards
                )
                QuickActionRow(
                    icon = Icons.Filled.Quiz,
                    title = "Lancer un quiz",
                    subtitle = "Teste-toi sur une fiche ou un sujet",
                    testTag = "quick_quiz",
                    onClick = onOpenQuiz
                )
                QuickActionRow(
                    icon = Icons.Filled.AutoAwesome,
                    title = "Poser une question à Gemini",
                    subtitle = "Tuteur intelligent, disponible même hors ligne",
                    testTag = "quick_tutor",
                    onClick = onOpenTutor
                )
            }
        }

        // 6. Recent Fiches
        if (recentNotes.isNotEmpty()) {
            item {
                Text("Fiches récentes", style = MaterialTheme.typography.titleLarge)
            }
            items(recentNotes, key = { it.id }) { note ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenNote(note) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(note.title, style = MaterialTheme.typography.titleMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = note.subjectName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = DateFormatters.formatMillisShort(note.createdAt),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = note.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMini(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val extra = LocalFianaranaColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extra.line),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun formatEventHeadline(ev: TimelineEvent): String = when (ev.kind) {
    "revision" -> "Révision · ${ev.title}"
    "cours" -> "Cours · ${ev.title}"
    "examen" -> "Examen · ${ev.title}"
    "devoir" -> "Devoir · ${ev.title}"
    else -> ev.title
}
