package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VolumeUp
import com.example.firebase.SyncStatus
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AgendaItemEntity
import com.example.data.AlarmEntity
import com.example.data.FianaranaRepository
import com.example.data.ScheduleSlotEntity
import com.example.data.SubjectEntity
import com.example.ui.components.ConfirmDeleteButton
import com.example.ui.components.DateFormatters
import com.example.ui.components.SubjectDot
import com.example.ui.components.TimelineEventRow
import com.example.ui.theme.LocalFianaranaColors
import com.example.ui.viewmodel.FianaranaUiState
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun PlanningScreen(
    state: FianaranaUiState,
    userEmail: String?,
    syncStatus: SyncStatus,
    onCreateSubject: suspend (String) -> SubjectEntity,
    onSaveSlot: (String?, Int, String, String, String, String, String, Int?) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onToggleSlotDone: (com.example.data.TimelineEvent) -> Unit,
    onSaveAgendaItem: (String?, String, String, String, String, String, Int?, Boolean) -> Unit,
    onDeleteAgendaItem: (String) -> Unit,
    onToggleAgendaDone: (AgendaItemEntity) -> Unit,
    onSaveAlarm: (String?, String, String, Set<Int>, Boolean) -> Unit,
    onToggleAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (String) -> Unit,
    onTestSound: () -> Unit,
    onToggleWakeLock: () -> Unit,
    onUpdateSnooze: (Int) -> Unit,
    onUpdateUserName: (String) -> Unit,
    onUpdateWeeklyGoal: (Double) -> Unit,
    onResetPlanning: () -> Unit,
    onSignOut: () -> Unit,
) {
    var activeSegment by remember { mutableIntStateOf(0) } // 0=Semaine, 1=Agenda, 2=Alarmes
    var selectedDay by remember { mutableIntStateOf(LocalDate.now().dayOfWeek.value) }
    var agendaFilter by remember { mutableStateOf("all") }

    var editingSlot by remember { mutableStateOf<Pair<Boolean, ScheduleSlotEntity?>>(false to null) }
    var editingItem by remember { mutableStateOf<Pair<Boolean, AgendaItemEntity?>>(false to null) }
    var editingAlarm by remember { mutableStateOf<Pair<Boolean, AlarmEntity?>>(false to null) }

    if (editingSlot.first) {
        SlotEditorDialog(
            initialSlot = editingSlot.second,
            defaultDay = selectedDay,
            subjects = state.subjects,
            onCreateSubject = onCreateSubject,
            onSave = { id, dow, st, en, subId, kind, place, lead ->
                selectedDay = dow
                onSaveSlot(id, dow, st, en, subId, kind, place, lead)
            },
            onDelete = onDeleteSlot,
            onDismiss = { editingSlot = false to null }
        )
    }

    if (editingItem.first) {
        AgendaItemEditorDialog(
            initialItem = editingItem.second,
            presetType = if (agendaFilter == "all") "devoir" else agendaFilter,
            subjects = state.subjects,
            onCreateSubject = onCreateSubject,
            onSave = onSaveAgendaItem,
            onDelete = onDeleteAgendaItem,
            onDismiss = { editingItem = false to null }
        )
    }

    if (editingAlarm.first) {
        AlarmEditorDialog(
            initialAlarm = editingAlarm.second,
            onSave = onSaveAlarm,
            onDelete = onDeleteAlarm,
            onDismiss = { editingAlarm = false to null }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            listOf("Semaine", "Agenda", "Alarmes").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = activeSegment == idx,
                    onClick = { activeSegment = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    modifier = Modifier.testTag("planning_seg_$idx")
                ) {
                    Text(label)
                }
            }
        }

        when (activeSegment) {
            0 -> WeekSection(
                state = state,
                selectedDay = selectedDay,
                onSelectDay = { selectedDay = it },
                onAddSlot = { editingSlot = true to null },
                onEditSlot = { slot -> editingSlot = true to slot },
                onToggleSlotDone = onToggleSlotDone,
            )
            1 -> AgendaSection(
                state = state,
                filter = agendaFilter,
                onFilterChange = { agendaFilter = it },
                onAddItem = { editingItem = true to null },
                onEditItem = { editingItem = true to it },
                onToggleDone = onToggleAgendaDone,
            )
            else -> AlarmsSection(
                state = state,
                userEmail = userEmail,
                syncStatus = syncStatus,
                onAddAlarm = { editingAlarm = true to null },
                onEditAlarm = { editingAlarm = true to it },
                onToggleAlarm = onToggleAlarm,
                onEditSlotById = { id ->
                    state.slots.firstOrNull { it.id == id }?.let { editingSlot = true to it }
                },
                onEditItemById = { id ->
                    state.agendaItems.firstOrNull { it.id == id }?.let { editingItem = true to it }
                },
                onTestSound = onTestSound,
                onToggleWakeLock = onToggleWakeLock,
                onUpdateSnooze = onUpdateSnooze,
                onUpdateUserName = onUpdateUserName,
                onUpdateWeeklyGoal = onUpdateWeeklyGoal,
                onResetPlanning = onResetPlanning,
                onSignOut = onSignOut,
            )
        }
    }
}

@Composable
private fun WeekSection(
    state: FianaranaUiState,
    selectedDay: Int,
    onSelectDay: (Int) -> Unit,
    onAddSlot: () -> Unit,
    onEditSlot: (ScheduleSlotEntity) -> Unit,
    onToggleSlotDone: (com.example.data.TimelineEvent) -> Unit,
) {
    val extra = LocalFianaranaColors.current
    val today = LocalDate.now()
    val monday = today.with(DayOfWeek.MONDAY)
    val selectedDate = monday.plusDays((selectedDay - 1).toLong())
    val subjectsById = state.subjectsById

    val dayEvents = remember(selectedDate, state.slots, state.completionKeys, subjectsById) {
        FianaranaRepository.eventsForDate(
            date = selectedDate,
            slots = state.slots,
            completions = state.completionKeys,
            agendaItems = emptyList(),
            alarms = emptyList(),
            subjectsById = subjectsById,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Emploi du temps", style = MaterialTheme.typography.headlineMedium)
                Button(
                    onClick = onAddSlot,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("add_slot_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ajouter")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (dow in 1..7) {
                    val d = monday.plusDays((dow - 1).toLong())
                    val isSelected = dow == selectedDay
                    val isToday = d == today
                    val hasRevision = state.slots.any { it.dayOfWeek == dow && it.kind == "revision" }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isToday && !isSelected) 1.5.dp else 1.dp,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isToday -> extra.seyesMargin
                                else -> extra.line
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 60.dp)
                            .clickable { onSelectDay(dow) }
                            .testTag("week_day_$dow")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = DateFormatters.frenchDaysShort[dow - 1],
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${d.dayOfMonth}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            !hasRevision -> androidx.compose.ui.graphics.Color.Transparent
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = DateFormatters.longDate(selectedDate).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleLarge,
            )
        }

        if (dayEvents.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, extra.line, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        "Journée libre. Appuie sur Ajouter pour planifier un cours ou une révision.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(dayEvents, key = { it.key }) { ev ->
                TimelineEventRow(
                    event = ev,
                    subject = subjectsById[ev.subjectId],
                    onClick = {
                        state.slots.firstOrNull { it.id == ev.id }?.let(onEditSlot)
                    },
                    onToggleDone = { onToggleSlotDone(ev) }
                )
            }
        }

        item {
            val ws = state.weekStats
            Text(
                text = "Révision planifiée cette semaine : ${DateFormatters.formatDurationMinutes(ws.totalPlannedMinutes)} en ${ws.totalSessions} séance" +
                    if (ws.totalSessions > 1) "s" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AgendaSection(
    state: FianaranaUiState,
    filter: String,
    onFilterChange: (String) -> Unit,
    onAddItem: () -> Unit,
    onEditItem: (AgendaItemEntity) -> Unit,
    onToggleDone: (AgendaItemEntity) -> Unit,
) {
    val extra = LocalFianaranaColors.current
    val today = LocalDate.now()
    val todayIso = today.toString()
    val subjectsById = state.subjectsById

    val filtered = remember(state.agendaItems, filter) {
        state.agendaItems.filter { filter == "all" || it.type == filter }
    }
    val pending = remember(filtered) {
        filtered.filter { !it.done }.sortedWith(compareBy({ it.dateIso }, { it.timeStr }))
    }
    val late = remember(pending, todayIso) { pending.filter { it.dateIso < todayIso } }
    val upcoming = remember(pending, todayIso) { pending.filter { it.dateIso >= todayIso } }
    val doneItems = remember(filtered) {
        filtered.filter { it.done }.sortedByDescending { it.dateIso }.take(8)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Agenda", style = MaterialTheme.typography.headlineMedium)
                Button(
                    onClick = onAddItem,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("add_agenda_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ajouter")
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf("all" to "Tout", "devoir" to "Devoirs", "examen" to "Examens", "tache" to "Tâches")
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { onFilterChange(key) },
                        label = { Text(label) },
                    )
                }
            }
        }

        if (late.isNotEmpty()) {
            item {
                Text(
                    "EN RETARD",
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.seyesMargin
                )
            }
            items(late, key = { it.id }) { item ->
                val ev = agendaToEvent(item)
                TimelineEventRow(
                    event = ev,
                    subject = subjectsById[item.subjectId],
                    onClick = { onEditItem(item) },
                    onToggleDone = { onToggleDone(item) }
                )
            }
        }

        val grouped = upcoming.groupBy { it.dateIso }
        grouped.forEach { (dateIso, dayItems) ->
            val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: today
            val header = DateFormatters.relativeDay(date, today).uppercase()
            item(key = "hdr_$dateIso") {
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(dayItems, key = { it.id }) { item ->
                val ev = agendaToEvent(item)
                TimelineEventRow(
                    event = ev,
                    subject = subjectsById[item.subjectId],
                    onClick = { onEditItem(item) },
                    onToggleDone = { onToggleDone(item) }
                )
            }
        }

        if (pending.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, extra.line, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        "Rien à faire pour ce filtre. Ajoute un devoir, un examen ou une tâche.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (doneItems.isNotEmpty()) {
            item {
                Text(
                    "TERMINÉS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(doneItems, key = { "done_${it.id}" }) { item ->
                val ev = agendaToEvent(item)
                TimelineEventRow(
                    event = ev,
                    subject = subjectsById[item.subjectId],
                    onClick = { onEditItem(item) },
                    onToggleDone = { onToggleDone(item) }
                )
            }
        }
    }
}

@Composable
private fun AlarmsSection(
    state: FianaranaUiState,
    userEmail: String?,
    syncStatus: SyncStatus,
    onAddAlarm: () -> Unit,
    onEditAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity) -> Unit,
    onEditSlotById: (String) -> Unit,
    onEditItemById: (String) -> Unit,
    onTestSound: () -> Unit,
    onToggleWakeLock: () -> Unit,
    onUpdateSnooze: (Int) -> Unit,
    onUpdateUserName: (String) -> Unit,
    onUpdateWeeklyGoal: (Double) -> Unit,
    onResetPlanning: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val extra = LocalFianaranaColors.current
    val subjectsById = state.subjectsById

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    var nameDraft by remember(state.profile.name) { mutableStateOf(state.profile.name) }
    var goalDraft by remember(state.profile.weeklyGoalHours) {
        mutableStateOf(state.profile.weeklyGoalHours.toString().removeSuffix(".0"))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Alarmes et réglages", style = MaterialTheme.typography.headlineMedium)
        }

        // Sound, Notifications & Screen Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.line),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Son, notifications et écran", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Les réveils et rappels de révision utilisent les notifications Android et la sonnerie de l'appareil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onTestSound,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("test_sound_button")
                        ) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tester le son")
                        }
                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Autoriser notifs")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Garder l'écran allumé pendant l'étude", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = state.profile.keepScreenOn,
                            onCheckedChange = { onToggleWakeLock() }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Répéter après :", style = MaterialTheme.typography.bodyMedium)
                        listOf(5, 10, 15).forEach { mins ->
                            FilterChip(
                                selected = state.profile.snoozeMinutes == mins,
                                onClick = { onUpdateSnooze(mins) },
                                label = { Text("$mins min") }
                            )
                        }
                    }
                }
            }
        }

        // Réveils header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Réveils", style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = onAddAlarm,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("add_alarm_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ajouter")
                }
            }
        }

        if (state.alarms.isEmpty()) {
            item {
                Text(
                    "Aucun réveil configuré.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(state.alarms, key = { it.id }) { alarm ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extra.line),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditAlarm(alarm) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = alarm.timeStr,
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (alarm.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${alarm.label} · ${DateFormatters.alarmDaysText(alarm.daysCsv)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = alarm.enabled,
                            onCheckedChange = { onToggleAlarm(alarm) }
                        )
                    }
                }
            }
        }

        // Active Reminders
        val slotReminders = state.slots.filter { it.alarmLeadMinutes != null }
        val itemReminders = state.agendaItems.filter { !it.done && it.alarmLeadMinutes != null && it.timeStr.isNotBlank() }

        item {
            Text("Rappels de révision et d'examen", style = MaterialTheme.typography.titleLarge)
        }

        if (slotReminders.isEmpty() && itemReminders.isEmpty()) {
            item {
                Text(
                    "Aucun rappel actif. Choisis un rappel dans un créneau (Semaine) ou un examen (Agenda).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(slotReminders, key = { "rem_s_${it.id}" }) { slot ->
                val subj = subjectsById[slot.subjectId]
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditSlotById(slot.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SubjectDot(subj?.colorIndex ?: 0)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(subj?.name ?: "Cours", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "${DateFormatters.kindLabel(slot.kind)} · ${DateFormatters.frenchDaysShort[slot.dayOfWeek - 1]} ${slot.startTime}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(DateFormatters.leadShort(slot.alarmLeadMinutes ?: 0), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            items(itemReminders, key = { "rem_i_${it.id}" }) { item ->
                val subj = subjectsById[item.subjectId]
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditItemById(item.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SubjectDot(subj?.colorIndex ?: 0)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "${DateFormatters.kindLabel(item.type)} · ${item.dateIso} ${item.timeStr}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(DateFormatters.leadShort(item.alarmLeadMinutes ?: 0), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Personal Goals
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.line),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Mon objectif", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = {
                            nameDraft = it
                            onUpdateUserName(it)
                        },
                        label = { Text("Prénom (facultatif)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = goalDraft,
                        onValueChange = { txt ->
                            goalDraft = txt
                            txt.replace(',', '.').toDoubleOrNull()?.let { onUpdateWeeklyGoal(it) }
                        },
                        label = { Text("Heures de révision par semaine") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Account & cloud sync + reset
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.line),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (syncStatus is SyncStatus.Error) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = if (syncStatus is SyncStatus.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Compte Google et synchronisation", style = MaterialTheme.typography.titleMedium)
                    }
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = "Connecté : $userEmail",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        text = when (syncStatus) {
                            SyncStatus.Syncing -> "Synchronisation cloud en cours..."
                            SyncStatus.Synced -> "Synchronisé avec Firebase Firestore et sauvegardé localement pour le mode hors ligne."
                            is SyncStatus.Error -> syncStatus.message
                            SyncStatus.Idle -> "Sauvegarde cloud prête et cache local hors ligne actif."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (syncStatus is SyncStatus.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Se déconnecter")
                    }
                    ConfirmDeleteButton(
                        label = "Réinitialiser le planning et les alarmes",
                        confirmLabel = "Confirmer : tout effacer",
                        onConfirm = onResetPlanning,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun agendaToEvent(item: AgendaItemEntity) = com.example.data.TimelineEvent(
    key = "i:${item.id}",
    id = item.id,
    refType = "item",
    date = runCatching { LocalDate.parse(item.dateIso) }.getOrDefault(LocalDate.now()),
    time = if (item.timeStr.isNotBlank()) runCatching { java.time.LocalTime.parse(item.timeStr) }.getOrNull() else null,
    endTime = null,
    kind = item.type,
    title = item.title,
    subjectId = item.subjectId,
    place = "",
    alarmLeadMinutes = if (item.timeStr.isNotBlank()) item.alarmLeadMinutes else null,
    done = item.done,
)
