package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DeckWithCards
import com.example.data.NoteEntity
import com.example.data.QuizResultEntity
import com.example.ui.components.ConfirmDeleteButton
import com.example.ui.components.DateFormatters
import com.example.ui.theme.LocalFianaranaColors
import com.example.ui.viewmodel.FlashcardStudySession
import com.example.ui.viewmodel.QuizSession

@Composable
fun StudyScreen(
    initialSegment: Int,
    decks: List<DeckWithCards>,
    notes: List<NoteEntity>,
    quizResults: List<QuizResultEntity>,
    effectiveOffline: Boolean,
    isGeneratingDeck: Boolean,
    isGeneratingQuiz: Boolean,
    studySession: FlashcardStudySession?,
    quizSession: QuizSession?,
    onGenerateDeck: (String, String, Int, () -> Unit) -> Unit,
    onCreateEmptyDeck: (String, (String) -> Unit) -> Unit,
    onAddCardToDeck: (String, String, String, Int) -> Unit,
    onDeleteCard: (String) -> Unit,
    onDeleteDeck: (String) -> Unit,
    onStartStudy: (DeckWithCards) -> Unit,
    onFlipStudyCard: () -> Unit,
    onAnswerStudyCard: (Boolean) -> Unit,
    onCloseStudy: () -> Unit,
    onGenerateQuiz: (String, String, Int) -> Unit,
    onStartSampleQuiz: () -> Unit,
    onReplayQuiz: (QuizResultEntity) -> Unit,
    onPickQuizOption: (Int) -> Unit,
    onNextQuizQuestion: () -> Unit,
    onRestartQuiz: () -> Unit,
    onCloseQuiz: () -> Unit,
) {
    var activeSegment by remember(initialSegment) { mutableIntStateOf(initialSegment) }
    var openDeckId by remember { mutableStateOf<String?>(null) }
    var showNewDeckDialog by remember { mutableStateOf(false) }

    val openDeck = remember(decks, openDeckId) {
        openDeckId?.let { id -> decks.firstOrNull { it.deck.id == id } }
    }

    if (showNewDeckDialog) {
        NewDeckDialog(
            effectiveOffline = effectiveOffline,
            isGenerating = isGeneratingDeck,
            onGenerate = { title, source, count ->
                onGenerateDeck(title, source, count) { showNewDeckDialog = false }
            },
            onCreateEmpty = { title ->
                onCreateEmptyDeck(title) { newId ->
                    showNewDeckDialog = false
                    openDeckId = newId
                }
            },
            onDismiss = { showNewDeckDialog = false }
        )
    }

    if (openDeck != null) {
        DeckDetailDialog(
            deckWithCards = openDeck,
            onStartStudy = {
                openDeckId = null
                onStartStudy(openDeck)
            },
            onAddCard = { q, a -> onAddCardToDeck(openDeck.deck.id, q, a, openDeck.cards.size) },
            onDeleteCard = onDeleteCard,
            onDeleteDeck = {
                onDeleteDeck(openDeck.deck.id)
                openDeckId = null
            },
            onDismiss = { openDeckId = null }
        )
    }

    if (studySession != null) {
        FlashcardStudyDialog(
            session = studySession,
            onFlip = onFlipStudyCard,
            onAnswer = onAnswerStudyCard,
            onRestart = {
                decks.firstOrNull { it.deck.id == studySession.deckId }?.let(onStartStudy)
            },
            onDismiss = onCloseStudy,
        )
    }

    if (quizSession != null) {
        QuizRunnerDialog(
            session = quizSession,
            onPickOption = onPickQuizOption,
            onNext = onNextQuizQuestion,
            onRestart = onRestartQuiz,
            onDismiss = onCloseQuiz,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            listOf("Cartes mémoire", "Quiz").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = activeSegment == idx,
                    onClick = { activeSegment = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                    modifier = Modifier.testTag("study_seg_$idx")
                ) {
                    Text(label)
                }
            }
        }

        if (activeSegment == 0) {
            FlashcardsListSection(
                decks = decks,
                onNewDeck = { showNewDeckDialog = true },
                onOpenDeck = { openDeckId = it.deck.id }
            )
        } else {
            QuizGeneratorSection(
                notes = notes,
                quizResults = quizResults,
                effectiveOffline = effectiveOffline,
                isGenerating = isGeneratingQuiz,
                onGenerateQuiz = onGenerateQuiz,
                onStartSampleQuiz = onStartSampleQuiz,
                onReplayQuiz = onReplayQuiz,
            )
        }
    }
}

@Composable
private fun FlashcardsListSection(
    decks: List<DeckWithCards>,
    onNewDeck: () -> Unit,
    onOpenDeck: (DeckWithCards) -> Unit,
) {
    val extra = LocalFianaranaColors.current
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
                Text("Cartes mémoire", style = MaterialTheme.typography.headlineMedium)
                Button(
                    onClick = onNewDeck,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("new_deck_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nouveau")
                }
            }
        }

        if (decks.isEmpty()) {
            item {
                Text(
                    "Aucun paquet. Crée-en un à partir d'un sujet ou d'une fiche.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(decks, key = { it.deck.id }) { d ->
                val progress = if (d.totalCount > 0) d.knownCount.toFloat() / d.totalCount else 0f
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDeck(d) }
                        .testTag("deck_card_${d.deck.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(d.deck.title, style = MaterialTheme.typography.titleMedium)
                            if (d.deck.isExample) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(extra.goldSoft)
                                        .padding(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Text("Exemple", style = MaterialTheme.typography.labelMedium, color = extra.gold)
                                }
                            }
                        }
                        Text(
                            "${d.totalCount} carte" + (if (d.totalCount > 1) "s" else "") +
                                " · ${d.knownCount} sue" + (if (d.knownCount > 1) "s" else ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = extra.surfaceElevated,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewDeckDialog(
    effectiveOffline: Boolean,
    isGenerating: Boolean,
    onGenerate: (String, String, Int) -> Unit,
    onCreateEmpty: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(10) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau paquet") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre du paquet") },
                    placeholder = { Text("Ex. : Les volcans") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Sujet ou extrait de cours") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cartes :", style = MaterialTheme.typography.bodyMedium)
                    listOf(6, 10, 15).forEach { n ->
                        FilterChip(
                            selected = count == n,
                            onClick = { count = n },
                            label = { Text("$n") }
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = {
                        if (title.isBlank()) {
                            errorMsg = "Donne un titre au paquet."
                            return@OutlinedButton
                        }
                        onCreateEmpty(title.trim())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Créer un paquet vide")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val t = title.trim()
                val s = source.trim()
                if (t.isBlank() && s.isBlank()) {
                    errorMsg = "Donne un titre ou un sujet."
                    return@Button
                }
                onGenerate(t.ifBlank { s.take(40) }, s.ifBlank { t }, count)
            }) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        isGenerating -> "Annuler"
                        effectiveOffline -> "Créer (hors ligne)"
                        else -> "Générer avec Gemini"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}

@Composable
private fun DeckDetailDialog(
    deckWithCards: DeckWithCards,
    onStartStudy: () -> Unit,
    onAddCard: (String, String) -> Unit,
    onDeleteCard: (String) -> Unit,
    onDeleteDeck: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extra = LocalFianaranaColors.current
    var newQ by remember { mutableStateOf("") }
    var newA by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                        text = deckWithCards.deck.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = extra.line)

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            "${deckWithCards.totalCount} carte" + (if (deckWithCards.totalCount > 1) "s" else "") +
                                " · ${deckWithCards.knownCount} sue" + (if (deckWithCards.knownCount > 1) "s" else ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item {
                        Button(
                            onClick = onStartStudy,
                            enabled = deckWithCards.cards.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("start_study_button")
                        ) {
                            Text(if (deckWithCards.cards.isNotEmpty()) "Étudier" else "Ajoute une carte pour étudier")
                        }
                    }

                    items(deckWithCards.cards, key = { it.id }) { card ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extra.line),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(card.question, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                                    Text(card.answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (card.known) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer)
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("sue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                IconButton(onClick = { onDeleteCard(card.id) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Supprimer la carte")
                                }
                            }
                        }
                    }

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
                                Text("Ajouter une carte", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(
                                    value = newQ,
                                    onValueChange = { newQ = it },
                                    label = { Text("Question") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = newA,
                                    onValueChange = { newA = it },
                                    label = { Text("Réponse") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (errorMsg != null) {
                                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (newQ.isBlank() || newA.isBlank()) {
                                            errorMsg = "Écris la question et la réponse."
                                            return@OutlinedButton
                                        }
                                        errorMsg = null
                                        onAddCard(newQ.trim(), newA.trim())
                                        newQ = ""
                                        newA = ""
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ajouter")
                                }
                            }
                        }
                    }

                    item {
                        ConfirmDeleteButton(
                            label = "Supprimer le paquet",
                            confirmLabel = "Confirmer la suppression",
                            onConfirm = onDeleteDeck,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardStudyDialog(
    session: FlashcardStudySession,
    onFlip: () -> Unit,
    onAnswer: (Boolean) -> Unit,
    onRestart: () -> Unit,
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
                        session.deckTitle,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = extra.line)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (session.done) {
                        Text("Séance terminée", style = MaterialTheme.typography.headlineMedium)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extra.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text("${session.gotCount}/${session.cards.size}", style = MaterialTheme.typography.displayLarge)
                                Text("cartes sues pendant cette séance", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Terminer")
                        }
                        OutlinedButton(
                            onClick = onRestart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Recommencer")
                        }
                    } else {
                        val card = session.cards[session.position]
                        val progress = session.position.toFloat() / session.cards.size.coerceAtLeast(1)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Carte ${session.position + 1} sur ${session.cards.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${session.gotCount} sue" + if (session.gotCount > 1) "s" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp)),
                        )

                        val bgColor by animateColorAsState(
                            targetValue = if (session.flipped) extra.goldSoft else MaterialTheme.colorScheme.surface,
                            label = "flipCardBg"
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (session.flipped) extra.gold else extra.line,
                            label = "flipCardBorder"
                        )

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = bgColor,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 260.dp)
                                .clickable(onClick = onFlip)
                                .testTag("study_flip_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (session.flipped) "RÉPONSE" else "QUESTION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = if (session.flipped) card.answer else card.question,
                                    style = MaterialTheme.typography.headlineMedium,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        if (session.flipped) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { onAnswer(false) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("card_again_button")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("À revoir")
                                }
                                Button(
                                    onClick = { onAnswer(true) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("card_known_button")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Je sais")
                                }
                            }
                        } else {
                            Text(
                                "Touche la carte pour voir la réponse.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuizGeneratorSection(
    notes: List<NoteEntity>,
    quizResults: List<QuizResultEntity>,
    effectiveOffline: Boolean,
    isGenerating: Boolean,
    onGenerateQuiz: (String, String, Int) -> Unit,
    onStartSampleQuiz: () -> Unit,
    onReplayQuiz: (QuizResultEntity) -> Unit,
) {
    val extra = LocalFianaranaColors.current
    var selectedNoteId by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(5) }
    var expanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val selectedNote = notes.firstOrNull { it.id == selectedNoteId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Quiz", style = MaterialTheme.typography.headlineMedium)
        }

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
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded }
                    ) {
                        OutlinedTextField(
                            value = selectedNote?.title ?: "Un sujet libre",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("À partir de") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Un sujet libre") },
                                onClick = { selectedNoteId = ""; expanded = false }
                            )
                            notes.forEach { n ->
                                DropdownMenuItem(
                                    text = { Text(n.title) },
                                    onClick = { selectedNoteId = n.id; expanded = false }
                                )
                            }
                        }
                    }

                    if (selectedNote == null) {
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text("Sujet") },
                            placeholder = { Text("Ex. : Les fractions, Madagascar au XIXe siècle") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quiz_topic_input")
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Questions :", style = MaterialTheme.typography.bodyMedium)
                        listOf(5, 8, 10).forEach { n ->
                            FilterChip(
                                selected = count == n,
                                onClick = { count = n },
                                label = { Text("$n") }
                            )
                        }
                    }

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }

                    Button(
                        onClick = {
                            val src = selectedNote?.let { "« ${it.title} » (${it.subjectName})\n\n${it.body}" }
                                ?: topic.trim()
                            if (src.isBlank()) {
                                errorMsg = "Écris un sujet ou choisis une fiche."
                                return@Button
                            }
                            errorMsg = null
                            onGenerateQuiz(selectedNote?.title ?: topic.trim(), src, count)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("generate_quiz_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isGenerating -> "Génération… toucher pour annuler"
                                effectiveOffline -> "Générer le quiz (hors ligne)"
                                else -> "Générer avec Gemini"
                            }
                        )
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onStartSampleQuiz,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("sample_quiz_button")
            ) {
                Text("Essayer le quiz d'exemple (hors ligne)")
            }
        }

        if (quizResults.isNotEmpty()) {
            item {
                Text("Derniers résultats (rejouables hors ligne)", style = MaterialTheme.typography.titleMedium)
            }
            items(quizResults, key = { it.id }) { res ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onReplayQuiz(res) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(res.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                            Text(
                                DateFormatters.formatMillisShort(res.dateMillis),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("${res.score}/${res.total}", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizRunnerDialog(
    session: QuizSession,
    onPickOption: (Int) -> Unit,
    onNext: () -> Unit,
    onRestart: () -> Unit,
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quitter le quiz")
                    }
                    Text(
                        text = session.title,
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
                    if (session.done) {
                        val ratio = session.score.toFloat() / session.questions.size.coerceAtLeast(1)
                        val msg = when {
                            ratio >= 0.8f -> "Très bien, tu maîtrises."
                            ratio >= 0.5f -> "Bon début. Relis les explications et recommence."
                            else -> "Pas de panique : relis ta fiche puis réessaie."
                        }
                        Text("Quiz terminé", style = MaterialTheme.typography.headlineMedium)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extra.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${session.score}/${session.questions.size}", style = MaterialTheme.typography.displayLarge)
                                Text(msg, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(
                            onClick = onRestart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Rejouer")
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Nouveau quiz")
                        }
                    } else {
                        val q = session.questions[session.currentIndex]
                        val picked = session.pickedOption
                        val progress = session.currentIndex.toFloat() / session.questions.size.coerceAtLeast(1)

                        Text(
                            "Question ${session.currentIndex + 1} sur ${session.questions.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp))
                        )
                        Text(q.question, style = MaterialTheme.typography.headlineMedium)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            q.options.forEachIndexed { idx, opt ->
                                val bg = when {
                                    picked == null -> MaterialTheme.colorScheme.surface
                                    idx == q.answerIndex -> extra.goodSoft
                                    idx == picked -> extra.badSoft
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val border = when {
                                    picked == null -> extra.line
                                    idx == q.answerIndex -> extra.good
                                    idx == picked -> extra.bad
                                    else -> extra.line
                                }
                                val marker = when {
                                    picked == null -> ('A' + idx).toString()
                                    idx == q.answerIndex -> "✓"
                                    idx == picked -> "✗"
                                    else -> ('A' + idx).toString()
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg,
                                    border = BorderStroke(1.dp, border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clickable(enabled = picked == null) { onPickOption(idx) }
                                        .testTag("quiz_option_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            marker,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.width(22.dp)
                                        )
                                        Text(opt, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }

                        if (picked != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, extra.line),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        if (picked == q.answerIndex) "Bonne réponse." else "Pas tout à fait.",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (q.explanation.isNotBlank()) {
                                        Text(q.explanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            Button(
                                onClick = onNext,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("quiz_next_button")
                            ) {
                                Text(
                                    if (session.currentIndex + 1 >= session.questions.size) "Voir mon score" else "Question suivante"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
