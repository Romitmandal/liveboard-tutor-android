package com.romit.liveboardtutor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.romit.liveboardtutor.data.BridgeStatus
import com.romit.liveboardtutor.data.DiagramAnchorStore
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.StoredLessonSummary
import com.romit.liveboardtutor.data.ThemeMode
import com.romit.liveboardtutor.data.TutorUiState
import com.romit.liveboardtutor.player.TutorController
import com.romit.liveboardtutor.ui.components.AnchorEditorDialog
import com.romit.liveboardtutor.ui.components.BridgeSettingsSheet
import com.romit.liveboardtutor.ui.components.LessonsSheet
import com.romit.liveboardtutor.ui.components.NotebookPageView
import com.romit.liveboardtutor.ui.components.PlaybackDock
import com.romit.liveboardtutor.ui.components.TopStatusBar
import com.romit.liveboardtutor.ui.components.WhiteboardCanvas
import kotlinx.coroutines.launch

@Composable
fun TutorScreen(
    uiState: TutorUiState,
    bridgeStatus: BridgeStatus,
    bridgeEnabled: Boolean,
    diagramsFolderUri: String?,
    diagramsFolderLabel: String,
    themeMode: ThemeMode,
    autoPlayOnDraw: Boolean,
    repository: LessonRepository,
    anchorStore: DiagramAnchorStore,
    controller: TutorController,
    onCycleTheme: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSetAutoPlayOnDraw: (Boolean) -> Unit,
    onToggleBridge: (Boolean) -> Unit,
    onRestartBridge: (Int) -> Unit,
    onPickDiagramsFolder: () -> Unit,
    onResetDiagramsFolder: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showBridgeSheet by remember { mutableStateOf(false) }
    var showLessonsSheet by remember { mutableStateOf(false) }
    var showAnchorEditor by remember { mutableStateOf(false) }
    var savedLessons by remember { mutableStateOf<List<StoredLessonSummary>>(emptyList()) }
    var localAutoPlay by remember(autoPlayOnDraw) { mutableStateOf(autoPlayOnDraw) }

    LaunchedEffect(uiState.bridgeEventSeq) {
        val message = uiState.bridgeEventMessage
        if (uiState.bridgeEventSeq > 0L && !message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        containerColor = colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) { innerPadding ->
        // Responsive layout adapts cleanly between split-screen top half, floating windows, and full screen
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background)
                .padding(innerPadding),
        ) {
            val compactMode = maxHeight < 540.dp
            val boardPad = if (compactMode) 4.dp else 8.dp

            Column(modifier = Modifier.fillMaxSize()) {
                TopStatusBar(
                    lessonTitle = uiState.lesson?.title.orEmpty(),
                    bridgeStatus = bridgeStatus,
                    bridgeEnabled = bridgeEnabled,
                    compactMode = compactMode,
                    themeMode = themeMode,
                    onOpenLessons = {
                        savedLessons = repository.listLessons()
                        showLessonsSheet = true
                    },
                    onToggleBridge = { enable ->
                        onToggleBridge(enable)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (enable) "Local Bridge turned ON (:${bridgeStatus.port})"
                                else "Local Bridge turned OFF"
                            )
                        }
                    },
                    onOpenBridgeSettings = { showBridgeSheet = true },
                    onCycleTheme = onCycleTheme,
                )

                HorizontalDivider(color = colorScheme.outlineVariant)

                if (uiState.lesson?.isNotebookMode == true) {
                    NotebookPageView(
                        lesson = uiState.lesson,
                        currentStepIndex = uiState.currentStepIndex,
                        currentPositionMs = uiState.currentPositionMs,
                        durationMs = uiState.durationMs,
                        isPlaying = uiState.isPlaying,
                        isDwelling = uiState.isDwelling,
                        clockRevision = uiState.clockRevision,
                        clockProvider = { controller.clockAnchor },
                        diagramsFolderUri = diagramsFolderUri,
                        repository = repository,
                        anchorStore = anchorStore,
                        compactMode = compactMode,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = boardPad, vertical = boardPad),
                    )
                } else {
                    WhiteboardCanvas(
                        lessonId = uiState.lesson?.lessonId,
                        previousElements = uiState.previousCompletedElements,
                        step = uiState.currentStep,
                        stepProgress = uiState.stepProgress,
                        currentPositionMs = uiState.currentPositionMs,
                        durationMs = uiState.durationMs,
                        isPlaying = uiState.isPlaying,
                        isDwelling = uiState.isDwelling,
                        clockRevision = uiState.clockRevision,
                        clockProvider = { controller.clockAnchor },
                        diagramsFolderUri = diagramsFolderUri,
                        repository = repository,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = boardPad, vertical = boardPad),
                    )
                }

                HorizontalDivider(color = colorScheme.outlineVariant)

                PlaybackDock(
                    uiState = uiState,
                    compactMode = compactMode,
                    onTogglePlayPause = controller::togglePlayPause,
                    onPrevStep = controller::previousStep,
                    onNextStep = controller::nextStep,
                    onReplayStep = controller::replayStep,
                    onSeek = controller::seekTo,
                    onSelectStep = { idx -> controller.goToStep(idx, autoPlay = uiState.isPlaying) },
                    onCycleSpeed = { controller.cycleSpeed() },
                )
            }
        }
    }

    if (showBridgeSheet) {
        BridgeSettingsSheet(
            bridgeStatus = bridgeStatus,
            bridgeEnabled = bridgeEnabled,
            themeMode = themeMode,
            diagramsFolderUri = diagramsFolderUri,
            diagramsFolderLabel = diagramsFolderLabel,
            autoPlayOnDraw = localAutoPlay,
            repository = repository,
            onDismiss = { showBridgeSheet = false },
            onSelectTheme = onSelectTheme,
            onToggleBridge = { enable ->
                onToggleBridge(enable)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (enable) "Local Bridge turned ON (:${bridgeStatus.port})"
                        else "Local Bridge turned OFF"
                    )
                }
            },
            onApplyPort = { newPort ->
                onRestartBridge(newPort)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Restarting bridge on :$newPort")
                }
            },
            onPickDiagramsFolder = onPickDiagramsFolder,
            onResetDiagramsFolder = onResetDiagramsFolder,
            onOpenAnchorEditor = {
                showBridgeSheet = false
                showAnchorEditor = true
            },
            onToggleAutoPlay = { enabled ->
                localAutoPlay = enabled
                onSetAutoPlayOnDraw(enabled)
            },
            onNotify = { msg ->
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }

    if (showAnchorEditor) {
        AnchorEditorDialog(
            diagramsFolderUri = diagramsFolderUri,
            repository = repository,
            anchorStore = anchorStore,
            onPickDiagramsFolder = onPickDiagramsFolder,
            onNotify = { msg ->
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onDismiss = { showAnchorEditor = false },
        )
    }

    if (showLessonsSheet) {
        LessonsSheet(
            lessons = savedLessons,
            activeLessonId = uiState.lesson?.lessonId,
            onDismiss = { showLessonsSheet = false },
            onSelectLesson = { lessonId ->
                val lesson = repository.loadLesson(lessonId)
                if (lesson != null) {
                    controller.loadLesson(lesson, startStepIndex = 0, autoPlay = true)
                }
                showLessonsSheet = false
            },
            onDeleteLesson = { lessonId ->
                repository.deleteLesson(lessonId)
                savedLessons = repository.listLessons()
                if (uiState.lesson?.lessonId == lessonId) {
                    val next = savedLessons.firstOrNull()?.let { repository.loadLesson(it.lessonId) }
                        ?: repository.ensureDemoLessonExists()
                    controller.loadLesson(next, startStepIndex = 0, autoPlay = false)
                }
            },
            onReloadDemo = {
                val demo = repository.resetDemoLesson()
                controller.loadLesson(demo, startStepIndex = 0, autoPlay = true)
                showLessonsSheet = false
            },
        )
    }
}
