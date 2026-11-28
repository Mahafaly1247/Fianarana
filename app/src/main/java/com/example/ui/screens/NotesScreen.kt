package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.NoteEntity
import com.example.ui.components.ConfirmDeleteButton
import com.example.ui.components.DateFormatters
import com.example.ui.components.SimpleMarkdownText
import com.example.ui.theme.LocalFianaranaColors
import com.example.ui.viewmodel.NoteAiUiState

private val DEFAULT_SUBJECTS = listOf(
    "Maths", "Physique-Chimie", "SVT", "Histoire-Géo",
    "Français", "Malagasy", "Anglais", "Philosophie", "Autre"
)

@Composable
fun NotesScreen(
    notes: List<NoteEntity>,
    subjectNames: List<String>,
    effectiveOffline: Boolean,
    noteAiState: NoteAiUiState,
    isDraftingNote: Boolean,
    isGeneratingDeck: Boolean,
    isGeneratingQuiz: Boolean,
    readingNoteId: String?,
    editingNote: Pair<Boolean, NoteEntity?>,
    onOpenReader: (String) -> Unit,
    onCloseReader: () -> Unit,
    onOpenEditor: (NoteEntity?) -> Unit,
    onCloseEditor: () -> Unit,
    onSummarizeNote: (NoteEntity) -> Unit,
    onExplainNote: (NoteEntity) -> Unit,
    onCreateCardsFromNote: (NoteEntity) -> Unit,
    onCreateQuizFromNote: (NoteEntity) -> Unit,
    onDraftNoteWithAi: (String, String, String, (String) -> Unit) -> Unit,
    onSaveNote: (String?, String, String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
) {
    val extra = LocalFianaranaColors.current
    var query by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("") }

    val availableSubjects = remember(notes) {
        val present = notes.map { it.subjectName }.toSet()
        (DEFAULT_SUBJECTS + subjectNames).distinct().filter { present.contains(it) }
    }

    val filteredNotes = remember(notes, query, selectedSubject) {
        val q = query.trim().lowercase()
        notes.filter { note ->
            (selectedSubject.isBlank() || note.subjectName == selectedSubject) &&
                (q.isBlank() || note.title.lowercase().contains(q) || note.body.lowercase().contains(q))
        }.sortedByDescending { it.createdAt }
    }

    val readingNote = remember(notes, readingNoteId) {
        readingNoteId?.let { id -> notes.firstOrNull { it.id == id } }
    }

    if (readingNote != null) {
        NoteReaderDialog(
            note = readingNote,
            effectiveOffline = effectiveOffline,
            noteAiState = noteAiState,
            isGeneratingDeck = isGeneratingDeck,
            isGeneratingQuiz = isGeneratingQuiz,
            onSummarize = { onSummarizeNote(readingNote) },
            onExplain = { onExplainNote(readingNote) },
            onCreateCards = { onCreateCardsFromNote(readingNote) },
            onCreateQuiz = { onCreateQuizFromNote(readingNote) },
            onEdit = { onOpenEditor(readingNote) },
            onDelete = {
                onDeleteNote(readingNote.id)
                onCloseReader()
            },
            onDismiss = onCloseReader,
        )
    }

    if (editingNote.first) {
        NoteEditorDialog(
            initialNote = editingNote.second,
            subjectChoices = (DEFAULT_SUBJECTS + subjectNames).distinct(),
            effectiveOffline = effectiveOffline,
            isDrafting = isDraftingNote,
            onDraftWithAi = onDraftNoteWithAi,
            onSave = { id, title, subj, body ->
                onSaveNote(id, title, subj, body)
                onCloseEditor()
            },
            onDismiss = onCloseEditor,
        )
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
                Text("Mes fiches", style = MaterialTheme.typography.headlineMedium)
                Button(
                    onClick = { onOpenEditor(null) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("new_note_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nouvelle")
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Rechercher une fiche") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_search_input")
            )
        }

        if (availableSubjects.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSubject.isBlank(),
                            onClick = { selectedSubject = "" },
                            label = { Text("Toutes") }
                        )
                    }
                    items(availableSubjects) { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj) }
                        )
                    }
                }
            }
        }

        if (filteredNotes.isEmpty()) {
            item {
                Text(
                    text = if (notes.isEmpty()) {
                        "Pas encore de fiche. Appuie sur « Nouvelle » pour écrire ta première fiche."
                    } else {
                        "Aucune fiche ne correspond à ta recherche."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(filteredNotes, key = { it.id }) { note ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenReader(note.id) }
                        .testTag("note_card_${note.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    note.subjectName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (note.isExample) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(extra.goldSoft)
                                        .padding(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        "Exemple",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extra.gold,
                                    )
                                }
                            }
                            Text(
                                DateFormatters.formatMillisShort(note.createdAt),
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
private fun NoteReaderDialog(
    note: NoteEntity,
    effectiveOffline: Boolean,
    noteAiState: NoteAiUiState,
    isGeneratingDeck: Boolean,
    isGeneratingQuiz: Boolean,
    onSummarize: () -> Unit,
    onExplain: () -> Unit,
    onCreateCards: () -> Unit,
    onCreateQuiz: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extra = LocalFianaranaColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                    Text(
                        text = "Fiche",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = extra.line)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(note.title, style = MaterialTheme.typography.headlineMedium)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                note.subjectName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (note.isExample) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(extra.goldSoft)
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text("Exemple", style = MaterialTheme.typography.labelMedium, color = extra.gold)
                            }
                        }
                        Text(
                            DateFormatters.formatMillisShort(note.createdAt),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onSummarize,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("note_summarize_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Résumer")
                        }
                        OutlinedButton(
                            onClick = onExplain,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("note_explain_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Expliquer")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onCreateCards,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("note_cards_button")
                        ) {
                            Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isGeneratingDeck) "Annuler…" else "Créer cartes")
                        }
                        OutlinedButton(
                            onClick = onCreateQuiz,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("note_quiz_button")
                        ) {
                            Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isGeneratingQuiz) "Annuler…" else "Créer quiz")
                        }
                    }

                    if (effectiveOffline) {
                        Text(
                            text = "Hors ligne : les boutons utilisent l'assistant local et les résumés en cache.",
                            style = MaterialTheme.typography.labelMedium,
                            color = extra.gold,
                        )
                    }

                    when (noteAiState) {
                        NoteAiUiState.Idle -> Unit
                        NoteAiUiState.Loading -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text("Réflexion avec Gemini…")
                                }
                            }
                        }
                        is NoteAiUiState.Streaming -> {
                            AiNoteOutputBox(text = noteAiState.text, isOffline = noteAiState.isOffline)
                        }
                        is NoteAiUiState.Success -> {
                            AiNoteOutputBox(text = noteAiState.text, isOffline = noteAiState.isOffline)
                        }
                        is NoteAiUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = extra.badSoft,
                                border = BorderStroke(1.dp, extra.bad),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = noteAiState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extra.bad,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extra.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = note.body,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onEdit,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Modifier")
                        }
                        ConfirmDeleteButton(
                            label = "Supprimer",
                            confirmLabel = "Confirmer",
                            onConfirm = onDelete,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiNoteOutputBox(text: String, isOffline: Boolean) {
    val extra = LocalFianaranaColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isOffline) extra.goldSoft else MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (isOffline) "ASSISTANT HORS LIGNE" else "GEMINI",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOffline) extra.gold else MaterialTheme.colorScheme.primary,
            )
            SimpleMarkdownText(markdown = text)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorDialog(
    initialNote: NoteEntity?,
    subjectChoices: List<String>,
    effectiveOffline: Boolean,
    isDrafting: Boolean,
    onDraftWithAi: (String, String, String, (String) -> Unit) -> Unit,
    onSave: (String?, String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extra = LocalFianaranaColors.current
    var title by remember { mutableStateOf(initialNote?.title ?: "") }
    var subject by remember { mutableStateOf(initialNote?.subjectName ?: "Maths") }
    var body by remember { mutableStateOf(initialNote?.body ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                    Text(
                        text = if (initialNote == null) "Nouvelle fiche" else "Modifier la fiche",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = extra.line)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Titre") },
                        placeholder = { Text("Ex. : Les fractions") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input")
                    )

                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded }
                    ) {
                        OutlinedTextField(
                            value = subject,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Matière") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            subjectChoices.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s) },
                                    onClick = { subject = s; expanded = false }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Contenu") },
                        placeholder = { Text("Écris ou colle ton cours ici…") },
                        minLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_body_input")
                    )

                    OutlinedButton(
                        onClick = {
                            onDraftWithAi(title, subject, body) { drafted -> body = drafted }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("note_draft_ai_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isDrafting -> "Génération… toucher pour annuler"
                                effectiveOffline -> "Générer un plan (hors ligne)"
                                else -> "Rédiger avec Gemini"
                            }
                        )
                    }

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (title.isBlank()) {
                                    errorMsg = "Donne un titre à ta fiche."
                                    return@Button
                                }
                                if (body.isBlank()) {
                                    errorMsg = "Ajoute un peu de contenu."
                                    return@Button
                                }
                                onSave(initialNote?.id, title, subject, body)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("save_note_button")
                        ) {
                            Text("Enregistrer")
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Annuler")
                        }
                    }
                }
            }
        }
    }
}
