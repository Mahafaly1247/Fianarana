package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessageEntity
import com.example.data.NoteEntity
import com.example.ui.components.SimpleMarkdownText
import com.example.ui.theme.LocalFianaranaColors

private val STARTER_PROMPTS = listOf(
    "Explique-moi la photosynthèse simplement",
    "Donne-moi un plan de révision pour le BEPC",
    "Comment mieux retenir mes leçons ?",
    "Corrige-moi : « 3² + 4² = 25, donc 5 ? »"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorScreen(
    messages: List<ChatMessageEntity>,
    notes: List<NoteEntity>,
    selectedNoteId: String,
    isBusy: Boolean,
    streamingText: String,
    errorMessage: String?,
    isOnline: Boolean,
    forceOfflineMode: Boolean,
    onSelectNote: (String) -> Unit,
    onToggleForceOffline: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onClearChat: () -> Unit,
) {
    val extra = LocalFianaranaColors.current
    val effectiveOffline = forceOfflineMode || !isOnline
    var draft by remember { mutableStateOf("") }
    var noteMenuExpanded by remember { mutableStateOf(false) }
    val selectedNote = notes.firstOrNull { it.id == selectedNoteId }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingText) {
        val total = messages.size + (if (isBusy) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Tuteur Gemini", style = MaterialTheme.typography.headlineMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleForceOffline)
                            .padding(vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = if (effectiveOffline) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = if (effectiveOffline) extra.gold else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                forceOfflineMode -> "Mode hors ligne forcé (toucher pour réactiver Gemini)"
                                !isOnline -> "Hors ligne · Assistant local actif sur tes fiches"
                                else -> "Gemini en ligne (bascule hors ligne auto si coupé)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (effectiveOffline) extra.gold else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (messages.isNotEmpty() && !isBusy) {
                    TextButton(onClick = onClearChat) {
                        Text("Effacer")
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = noteMenuExpanded,
                onExpandedChange = { noteMenuExpanded = !noteMenuExpanded }
            ) {
                OutlinedTextField(
                    value = selectedNote?.title ?: "Sans fiche de référence",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Fiche de référence") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(noteMenuExpanded) },
                    singleLine = true,
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = noteMenuExpanded,
                    onDismissRequest = { noteMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Sans fiche") },
                        onClick = { onSelectNote(""); noteMenuExpanded = false }
                    )
                    notes.forEach { n ->
                        DropdownMenuItem(
                            text = { Text("${n.title} (${n.subjectName})") },
                            onClick = { onSelectNote(n.id); noteMenuExpanded = false }
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && !isBusy) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Je t'explique un cours, je te donne des exemples et je t'aide à t'organiser (même hors ligne sur tes fiches et notions clés). Essaie :",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        STARTER_PROMPTS.forEach { prompt ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, extra.line),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSendMessage(prompt) }
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    if (isUser) {
                        Surface(
                            shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.widthIn(max = 320.dp)
                        ) {
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extra.line),
                            modifier = Modifier.widthIn(max = 340.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (msg.isOfflineResponse) "HORS LIGNE" else "GEMINI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (msg.isOfflineResponse) extra.gold else MaterialTheme.colorScheme.primary,
                                )
                                SimpleMarkdownText(markdown = msg.content)
                            }
                        }
                    }
                }
            }

            if (isBusy) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Surface(
                            shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extra.line),
                            modifier = Modifier.widthIn(max = 340.dp)
                        ) {
                            if (streamingText.isBlank()) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text("Réflexion…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "GEMINI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    SimpleMarkdownText(markdown = streamingText)
                                }
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extra.badSoft,
                        border = BorderStroke(1.dp, extra.bad),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.bad,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Pose ta question à Gemini…") },
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("tutor_input")
            )

            if (isBusy) {
                FilledIconButton(
                    onClick = onStopGeneration,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("tutor_stop_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = "Arrêter")
                }
            } else {
                FilledIconButton(
                    onClick = {
                        val txt = draft.trim()
                        if (txt.isNotEmpty()) {
                            draft = ""
                            onSendMessage(txt)
                        }
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("tutor_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Envoyer")
                }
            }
        }
    }
}
