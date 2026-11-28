package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.alarms.AlarmReceiver
import com.example.data.NoteEntity
import com.example.firebase.signOutWithCleanup
import com.example.ui.components.RavinalaLogo
import com.example.ui.components.RingingOverlay
import com.example.ui.components.StreakAndPointsRow
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PlanningScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.TutorScreen
import com.example.ui.theme.FianaranaTheme
import com.example.ui.theme.LocalFianaranaColors
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val APP_TABS = listOf(
    NavTab("home", "Accueil", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab("planning", "Planning", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavTab("notes", "Fiches", Icons.Filled.Description, Icons.Outlined.Description),
    NavTab("study", "Réviser", Icons.Filled.School, Icons.Outlined.School),
    NavTab("tutor", "Tuteur", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
)

class MainActivity : ComponentActivity() {

    private var pendingAlarmLaunch by mutableStateOf<Pair<String, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        extractAlarmExtras(intent)
        enableEdgeToEdge()

        setContent {
            FianaranaTheme {
                AppContent(
                    activity = this,
                    pendingAlarmLaunch = pendingAlarmLaunch,
                    onConsumeAlarmLaunch = { pendingAlarmLaunch = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractAlarmExtras(intent)
    }

    private fun extractAlarmExtras(intent: Intent?) {
        val title = intent?.getStringExtra(AlarmReceiver.EXTRA_TITLE)
        val sub = intent?.getStringExtra(AlarmReceiver.EXTRA_SUBTITLE)
        if (!title.isNullOrBlank()) {
            pendingAlarmLaunch = title to (sub ?: "Rappel Fianarana")
        }
    }
}

@Composable
private fun AppContent(
    activity: ComponentActivity,
    pendingAlarmLaunch: Pair<String, String>?,
    onConsumeAlarmLaunch: () -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val context = LocalContext.current
        val firestore = remember(context) {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }
        val uid = user.uid
        key(uid) {
            val vm: MainViewModel = viewModel(
                key = uid,
                factory = MainViewModel.factory(
                    application = activity.application,
                    firestore = firestore,
                    currentUserId = uid,
                )
            )
            FianaranaRoot(
                activity = activity,
                userEmail = user.email,
                pendingAlarmLaunch = pendingAlarmLaunch,
                onConsumeAlarmLaunch = onConsumeAlarmLaunch,
                vm = vm,
            )
        }
    }
}

@Composable
private fun FianaranaRoot(
    activity: ComponentActivity,
    userEmail: String?,
    pendingAlarmLaunch: Pair<String, String>?,
    onConsumeAlarmLaunch: () -> Unit,
    vm: MainViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val syncStatus by vm.syncStatus.collectAsStateWithLifecycle()
    val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()
    val noteAiState by vm.noteAiState.collectAsStateWithLifecycle()
    val isDraftingNote by vm.isDraftingNote.collectAsStateWithLifecycle()
    val isGeneratingDeck by vm.isGeneratingDeck.collectAsStateWithLifecycle()
    val isGeneratingQuiz by vm.isGeneratingQuiz.collectAsStateWithLifecycle()
    val chatSelectedNoteId by vm.chatSelectedNoteId.collectAsStateWithLifecycle()
    val chatBusy by vm.chatBusy.collectAsStateWithLifecycle()
    val chatStreamingText by vm.chatStreamingText.collectAsStateWithLifecycle()
    val chatError by vm.chatError.collectAsStateWithLifecycle()
    val quizSession by vm.quizSession.collectAsStateWithLifecycle()
    val studySession by vm.studySession.collectAsStateWithLifecycle()
    val ringingState by vm.ringingState.collectAsStateWithLifecycle()
    val clockMinuteTick by vm.clockMinuteTick.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"

    var studyInitialSegment by remember { mutableIntStateOf(0) }
    var readingNoteId by remember { mutableStateOf<String?>(null) }
    var editingNote by remember { mutableStateOf<Pair<Boolean, NoteEntity?>>(false to null) }

    LaunchedEffect(pendingAlarmLaunch) {
        if (pendingAlarmLaunch != null) {
            vm.triggerRing(pendingAlarmLaunch.first, pendingAlarmLaunch.second)
            onConsumeAlarmLaunch()
        }
    }

    LaunchedEffect(toastMsg) {
        val msg = toastMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    DisposableEffect(uiState.profile.keepScreenOn) {
        if (uiState.profile.keepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (ringingState != null) {
        RingingOverlay(
            state = ringingState!!,
            snoozeMinutes = uiState.profile.snoozeMinutes,
            onStop = vm::stopRinging,
            onSnooze = vm::snoozeRinging,
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RavinalaLogo()
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Fianarana",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            StreakAndPointsRow(
                                streak = uiState.streak,
                                points = uiState.profile.points,
                                effectiveOffline = uiState.effectiveOffline,
                                onToggleOffline = {
                                    vm.toggleForceOffline()
                                    val nextMsg = if (!uiState.forceOfflineMode) {
                                        "Mode hors ligne activé"
                                    } else {
                                        "Mode Gemini en ligne réactivé"
                                    }
                                    vm.showToast(nextMsg)
                                }
                            )
                        }
                        HorizontalDivider(color = LocalFianaranaColors.current.line)
                    }
                }
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        APP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        APP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 640.dp)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = "home",
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable("home") {
                                HomeScreen(
                                    state = uiState,
                                    clockMinuteTick = clockMinuteTick,
                                    onToggleSlotDone = vm::toggleSlotDone,
                                    onToggleAgendaDone = { itemId ->
                                        uiState.agendaItems.firstOrNull { it.id == itemId }
                                            ?.let(vm::toggleAgendaItemDone)
                                    },
                                    onOpenNote = { note ->
                                        vm.resetNoteAiState()
                                        readingNoteId = note.id
                                        navigateTab("notes")
                                    },
                                    onNewNote = {
                                        editingNote = true to null
                                        navigateTab("notes")
                                    },
                                    onOpenCards = {
                                        studyInitialSegment = 0
                                        navigateTab("study")
                                    },
                                    onOpenQuiz = {
                                        studyInitialSegment = 1
                                        navigateTab("study")
                                    },
                                    onOpenTutor = { navigateTab("tutor") },
                                    onOpenPlanning = { navigateTab("planning") },
                                    onUpdateExam = vm::updateExam,
                                    onClearSample = vm::clearSamplePlanning,
                                    onKeepSample = vm::keepSamplePlanning,
                                )
                            }

                            composable("planning") {
                                PlanningScreen(
                                    state = uiState,
                                    userEmail = userEmail,
                                    syncStatus = syncStatus,
                                    onCreateSubject = vm::createSubject,
                                    onSaveSlot = vm::saveSlot,
                                    onDeleteSlot = vm::deleteSlot,
                                    onToggleSlotDone = vm::toggleSlotDone,
                                    onSaveAgendaItem = vm::saveAgendaItem,
                                    onDeleteAgendaItem = vm::deleteAgendaItem,
                                    onToggleAgendaDone = vm::toggleAgendaItemDone,
                                    onSaveAlarm = vm::saveAlarm,
                                    onToggleAlarm = vm::toggleAlarm,
                                    onDeleteAlarm = vm::deleteAlarm,
                                    onTestSound = vm::testAlarmSound,
                                    onToggleWakeLock = vm::toggleKeepScreenOn,
                                    onUpdateSnooze = vm::updateSnoozeMinutes,
                                    onUpdateUserName = vm::updateUserName,
                                    onUpdateWeeklyGoal = vm::updateWeeklyGoal,
                                    onResetPlanning = vm::resetPlanningOnly,
                                    onSignOut = {
                                        signOutWithCleanup(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onBeforeSignOut = { vm.prepareForSignOut() },
                                        )
                                    },
                                )
                            }

                            composable("notes") {
                                NotesScreen(
                                    notes = uiState.notes,
                                    subjectNames = uiState.subjects.map { it.name },
                                    effectiveOffline = uiState.effectiveOffline,
                                    noteAiState = noteAiState,
                                    isDraftingNote = isDraftingNote,
                                    isGeneratingDeck = isGeneratingDeck,
                                    isGeneratingQuiz = isGeneratingQuiz,
                                    readingNoteId = readingNoteId,
                                    editingNote = editingNote,
                                    onOpenReader = { id ->
                                        vm.resetNoteAiState()
                                        readingNoteId = id
                                    },
                                    onCloseReader = {
                                        vm.resetNoteAiState()
                                        readingNoteId = null
                                    },
                                    onOpenEditor = { note -> editingNote = true to note },
                                    onCloseEditor = { editingNote = false to null },
                                    onSummarizeNote = vm::summarizeNote,
                                    onExplainNote = vm::explainNoteSimply,
                                    onCreateCardsFromNote = { note ->
                                        vm.generateFlashcardsFromNote(note) {
                                            readingNoteId = null
                                            studyInitialSegment = 0
                                            navigateTab("study")
                                        }
                                    },
                                    onCreateQuizFromNote = { note ->
                                        vm.generateQuizFromNote(note) {
                                            readingNoteId = null
                                            studyInitialSegment = 1
                                            navigateTab("study")
                                        }
                                    },
                                    onDraftNoteWithAi = vm::draftNoteWithAi,
                                    onSaveNote = vm::saveNote,
                                    onDeleteNote = vm::deleteNote,
                                )
                            }

                            composable("study") {
                                StudyScreen(
                                    initialSegment = studyInitialSegment,
                                    decks = uiState.decks,
                                    notes = uiState.notes,
                                    quizResults = uiState.quizResults,
                                    effectiveOffline = uiState.effectiveOffline,
                                    isGeneratingDeck = isGeneratingDeck,
                                    isGeneratingQuiz = isGeneratingQuiz,
                                    studySession = studySession,
                                    quizSession = quizSession,
                                    onGenerateDeck = { title, source, count, onDone ->
                                        vm.generateFlashcards(title, source, count, onDone = onDone)
                                    },
                                    onCreateEmptyDeck = vm::createEmptyDeck,
                                    onAddCardToDeck = vm::addCardToDeck,
                                    onDeleteCard = vm::deleteCard,
                                    onDeleteDeck = vm::deleteDeck,
                                    onStartStudy = vm::startFlashcardStudy,
                                    onFlipStudyCard = vm::flipStudyCard,
                                    onAnswerStudyCard = vm::answerStudyCard,
                                    onCloseStudy = vm::closeStudySession,
                                    onGenerateQuiz = { title, src, count ->
                                        vm.generateQuiz(title, src, count)
                                    },
                                    onStartSampleQuiz = vm::startSampleQuiz,
                                    onReplayQuiz = vm::replaySavedQuiz,
                                    onPickQuizOption = vm::pickQuizOption,
                                    onNextQuizQuestion = vm::nextQuizQuestion,
                                    onRestartQuiz = vm::restartCurrentQuiz,
                                    onCloseQuiz = vm::closeQuizSession,
                                )
                            }

                            composable("tutor") {
                                TutorScreen(
                                    messages = uiState.chatMessages,
                                    notes = uiState.notes,
                                    selectedNoteId = chatSelectedNoteId,
                                    isBusy = chatBusy,
                                    streamingText = chatStreamingText,
                                    errorMessage = chatError,
                                    isOnline = uiState.isOnline,
                                    forceOfflineMode = uiState.forceOfflineMode,
                                    onSelectNote = vm::selectChatNote,
                                    onToggleForceOffline = vm::toggleForceOffline,
                                    onSendMessage = vm::sendTutorMessage,
                                    onStopGeneration = vm::stopTutorGeneration,
                                    onClearChat = vm::clearTutorChat,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
