package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgendaItemEntity
import com.example.data.AlarmEntity
import com.example.data.ScheduleSlotEntity
import com.example.data.SubjectEntity
import com.example.ui.components.ConfirmDeleteButton
import com.example.ui.components.DateFormatters
import com.example.ui.theme.LocalFianaranaColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale

private val LEAD_OPTIONS = listOf(
    null to "Aucun rappel",
    0 to "À l'heure",
    5 to "5 min avant",
    10 to "10 min avant",
    15 to "15 min avant",
    30 to "30 min avant",
    60 to "1 h avant",
    120 to "2 h avant",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlotEditorDialog(
    initialSlot: ScheduleSlotEntity?,
    defaultDay: Int,
    subjects: List<SubjectEntity>,
    onCreateSubject: suspend (String) -> SubjectEntity,
    onSave: (
        id: String?,
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
        subjectId: String,
        kind: String,
        place: String,
        alarmLeadMinutes: Int?,
    ) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf(initialSlot?.kind ?: "revision") }
    var selectedSubId by remember { mutableStateOf(initialSlot?.subjectId ?: subjects.firstOrNull()?.id ?: "__new") }
    var newSubName by remember { mutableStateOf("") }
    var dayOfWeek by remember { mutableIntStateOf(initialSlot?.dayOfWeek ?: defaultDay) }
    var startTime by remember { mutableStateOf(initialSlot?.startTime ?: "18:00") }
    var endTime by remember { mutableStateOf(initialSlot?.endTime ?: "19:30") }
    var place by remember { mutableStateOf(initialSlot?.place ?: "") }
    var alarmLead by remember { mutableStateOf(initialSlot?.alarmLeadMinutes ?: if (initialSlot == null) 10 else null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    if (pickingStart) {
        SimpleTimePickerDialog(
            initial = startTime,
            onConfirm = { startTime = it; pickingStart = false },
            onDismiss = { pickingStart = false }
        )
    }
    if (pickingEnd) {
        SimpleTimePickerDialog(
            initial = endTime,
            onConfirm = { endTime = it; pickingEnd = false },
            onDismiss = { pickingEnd = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialSlot == null) "Nouveau créneau" else "Modifier le créneau")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DropdownField(
                    label = "Type",
                    selectedLabel = if (kind == "revision") "Révision" else "Cours",
                    options = listOf("revision" to "Révision", "cours" to "Cours"),
                    onSelect = { kind = it }
                )

                val subOptions = subjects.map { it.id to it.name } + ("__new" to "+ Nouvelle matière…")
                val subLabel = subOptions.firstOrNull { it.first == selectedSubId }?.second ?: "Choisir"
                DropdownField(
                    label = "Matière",
                    selectedLabel = subLabel,
                    options = subOptions,
                    onSelect = { selectedSubId = it }
                )

                if (selectedSubId == "__new") {
                    OutlinedTextField(
                        value = newSubName,
                        onValueChange = { newSubName = it },
                        label = { Text("Nom de la matière") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                DropdownField(
                    label = "Jour",
                    selectedLabel = DateFormatters.frenchDays[dayOfWeek - 1],
                    options = DateFormatters.frenchDays.mapIndexed { idx, name -> (idx + 1) to name },
                    onSelect = { dayOfWeek = it }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { pickingStart = true },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Filled.AccessTime, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Début $startTime")
                    }
                    OutlinedButton(
                        onClick = { pickingEnd = true },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Filled.AccessTime, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Fin $endTime")
                    }
                }

                OutlinedTextField(
                    value = place,
                    onValueChange = { place = it },
                    label = { Text("Lieu ou note (facultatif)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                DropdownField(
                    label = "Rappel sonore",
                    selectedLabel = LEAD_OPTIONS.firstOrNull { it.first == alarmLead }?.second ?: "Aucun rappel",
                    options = LEAD_OPTIONS,
                    onSelect = { alarmLead = it }
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (initialSlot != null) {
                    ConfirmDeleteButton(
                        label = "Supprimer ce créneau",
                        confirmLabel = "Confirmer la suppression",
                        onConfirm = {
                            onDelete(initialSlot.id)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val st = runCatching { LocalTime.parse(startTime) }.getOrNull()
                val en = runCatching { LocalTime.parse(endTime) }.getOrNull()
                if (st == null || en == null || !en.isAfter(st)) {
                    errorMsg = "L'heure de fin doit être après l'heure de début."
                    return@Button
                }
                if (selectedSubId == "__new" && newSubName.isBlank()) {
                    errorMsg = "Écris le nom de la nouvelle matière."
                    return@Button
                }
                scope.launch {
                    val finalSubId = if (selectedSubId == "__new") {
                        onCreateSubject(newSubName.trim()).id
                    } else {
                        selectedSubId
                    }
                    onSave(initialSlot?.id, dayOfWeek, startTime, endTime, finalSubId, kind, place, alarmLead)
                    onDismiss()
                }
            }) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaItemEditorDialog(
    initialItem: AgendaItemEntity?,
    presetType: String,
    subjects: List<SubjectEntity>,
    onCreateSubject: suspend (String) -> SubjectEntity,
    onSave: (
        id: String?,
        title: String,
        dateIso: String,
        timeStr: String,
        type: String,
        subjectId: String,
        alarmLeadMinutes: Int?,
        existingDone: Boolean,
    ) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(initialItem?.type ?: presetType) }
    var title by remember { mutableStateOf(initialItem?.title ?: "") }
    var selectedSubId by remember { mutableStateOf(initialItem?.subjectId ?: "") }
    var newSubName by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(initialItem?.dateIso ?: LocalDate.now().toString()) }
    var timeStr by remember { mutableStateOf(initialItem?.timeStr ?: "") }
    var alarmLead by remember { mutableStateOf(initialItem?.alarmLeadMinutes) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val initMs = runCatching {
            LocalDate.parse(dateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull() ?: System.currentTimeMillis()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        dateIso = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text("Valider") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Annuler") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        SimpleTimePickerDialog(
            initial = timeStr.ifBlank { "08:00" },
            onConfirm = { timeStr = it; showTimePicker = false },
            onDismiss = { showTimePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialItem == null) "Nouvel élément" else "Modifier") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DropdownField(
                    label = "Type",
                    selectedLabel = DateFormatters.kindLabel(type),
                    options = listOf("devoir" to "Devoir", "examen" to "Examen", "tache" to "Tâche"),
                    onSelect = { type = it }
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val subOptions = listOf("" to "Aucune matière") +
                    subjects.map { it.id to it.name } +
                    ("__new" to "+ Nouvelle matière…")
                val subLabel = subOptions.firstOrNull { it.first == selectedSubId }?.second ?: "Aucune matière"
                DropdownField(
                    label = "Matière",
                    selectedLabel = subLabel,
                    options = subOptions,
                    onSelect = { selectedSubId = it }
                )

                if (selectedSubId == "__new") {
                    OutlinedTextField(
                        value = newSubName,
                        onValueChange = { newSubName = it },
                        label = { Text("Nom de la matière") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Date : ${runCatching { DateFormatters.longDate(LocalDate.parse(dateIso)) }.getOrDefault(dateIso)}")
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Filled.AccessTime, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (timeStr.isBlank()) "Heure (facultatif)" else "Heure : $timeStr")
                    }
                    if (timeStr.isNotBlank()) {
                        TextButton(onClick = { timeStr = ""; alarmLead = null }) {
                            Text("Effacer")
                        }
                    }
                }

                DropdownField(
                    label = "Rappel sonore",
                    selectedLabel = LEAD_OPTIONS.firstOrNull { it.first == alarmLead }?.second ?: "Aucun rappel",
                    options = LEAD_OPTIONS,
                    onSelect = { alarmLead = it }
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }

                if (initialItem != null) {
                    ConfirmDeleteButton(
                        label = "Supprimer",
                        confirmLabel = "Confirmer la suppression",
                        onConfirm = {
                            onDelete(initialItem.id)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) {
                    errorMsg = "Donne un titre."
                    return@Button
                }
                if (alarmLead != null && timeStr.isBlank()) {
                    errorMsg = "Choisis une heure pour activer un rappel."
                    return@Button
                }
                if (selectedSubId == "__new" && newSubName.isBlank()) {
                    errorMsg = "Écris le nom de la nouvelle matière."
                    return@Button
                }
                scope.launch {
                    val finalSub = if (selectedSubId == "__new") {
                        onCreateSubject(newSubName.trim()).id
                    } else {
                        selectedSubId
                    }
                    onSave(
                        initialItem?.id,
                        title.trim(),
                        dateIso,
                        timeStr,
                        type,
                        finalSub,
                        alarmLead,
                        initialItem?.done ?: false
                    )
                    onDismiss()
                }
            }) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun AlarmEditorDialog(
    initialAlarm: AlarmEntity?,
    onSave: (id: String?, label: String, timeStr: String, days: Set<Int>, enabled: Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extra = LocalFianaranaColors.current
    var label by remember { mutableStateOf(initialAlarm?.label ?: "Réveil") }
    var timeStr by remember { mutableStateOf(initialAlarm?.timeStr ?: "06:30") }
    var selectedDays by remember {
        mutableStateOf(
            initialAlarm?.daysCsv
                ?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?.toSet() ?: setOf(1, 2, 3, 4, 5)
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showTimePicker by remember { mutableStateOf(false) }

    if (showTimePicker) {
        SimpleTimePickerDialog(
            initial = timeStr,
            onConfirm = { timeStr = it; showTimePicker = false },
            onDismiss = { showTimePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialAlarm == null) "Nouveau réveil" else "Modifier le réveil") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Filled.AccessTime, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Heure : $timeStr")
                }

                Text("Jours", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (d in 1..7) {
                        val checked = selectedDays.contains(d)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (checked) MaterialTheme.colorScheme.primary else extra.line
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .clickable {
                                    selectedDays = if (checked) selectedDays - d else selectedDays + d
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = DateFormatters.frenchDaysShort[d - 1],
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }

                if (initialAlarm != null) {
                    ConfirmDeleteButton(
                        label = "Supprimer le réveil",
                        confirmLabel = "Confirmer la suppression",
                        onConfirm = {
                            onDelete(initialAlarm.id)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (selectedDays.isEmpty()) {
                    errorMsg = "Choisis au moins un jour."
                    return@Button
                }
                onSave(
                    initialAlarm?.id,
                    label.trim().ifBlank { "Réveil" },
                    timeStr,
                    selectedDays,
                    initialAlarm?.enabled ?: true
                )
                onDismiss()
            }) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleTimePickerDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val parsed = runCatching { LocalTime.parse(initial) }.getOrNull() ?: LocalTime.of(8, 0)
    val state = rememberTimePickerState(initialHour = parsed.hour, initialMinute = parsed.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir l'heure") },
        text = { TimePicker(state = state) },
        confirmButton = {
            Button(onClick = {
                onConfirm(String.format(Locale.US, "%02d:%02d", state.hour, state.minute))
            }) { Text("Valider") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> DropdownField(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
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
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}
