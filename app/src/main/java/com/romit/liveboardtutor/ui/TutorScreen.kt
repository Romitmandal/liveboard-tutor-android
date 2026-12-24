package com.romit.liveboardtutor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romit.liveboardtutor.data.BridgeStatus
import com.romit.liveboardtutor.data.DiagramAnchorStore
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.StoredLessonSummary
import com.romit.liveboardtutor.data.ThemeMode
import com.romit.liveboardtutor.data.TutorUiState
import com.romit.liveboardtutor.player.TutorController
import com.romit.liveboardtutor.ui.components.AnchorEditorDialog
import com.romit.liveboardtutor.ui.components.BridgeSettingsSheet
import com.romit.liveboardtutor.ui.components.FloatingCaptionChip
import com.romit.liveboardtutor.ui.components.LessonsSheet
import com.romit.liveboardtutor.ui.components.NotebookPageView
import com.romit.liveboardtutor.ui.components.PlaybackDock
import com.romit.liveboardtutor.ui.components.TopStatusBar
import com.romit.liveboardtutor.ui.components.WhiteboardCanvas
import com.romit.liveboardtutor.ui.theme.LocalBoardPalette
import com.romit.liveboardtutor.ui.theme.UiFontFamily
import kotlinx.coroutines.delay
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
    val palette = LocalBoardPalette.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var showBridgeSheet by remember { mutableStateOf(false) }
    var showLessonsSheet by remember { mutableStateOf(false) }
    var showAnchorEditor by remember { mutableStateOf(false) }
    var savedLessons by remember { mutableStateOf<List<StoredLessonSummary>>(emptyList()) }
    var localAutoPlay by remember(autoPlayOnDraw) { mutableStateOf(autoPlayOnDraw) }

    // Full-Screen Mode state & 3s auto-hide controls state machine
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var wasPlayingInFullscreen by remember { mutableStateOf(uiState.isPlaying) }

    // Shared manual-zoom tracking across both Notebook diagrams and legacy WhiteboardCanvas
    var isCanvasZoomed by remember { mutableStateOf(false) }
    var isDiagramZoomed by remember { mutableStateOf(false) }
    var resetViewTrigger by remember { mutableIntStateOf(0) }
    val isAnyManuallyZoomed = isCanvasZoomed || isDiagramZoomed

    // Brief centered gesture toast feedback inside Full-Screen Mode
    var gestureFeedbackText by remember { mutableStateOf<String?>(null) }
    var gestureFeedbackSeq by remember { mutableIntStateOf(0) }

    fun showGestureFeedback(msg: String) {
        gestureFeedbackText = msg
        gestureFeedbackSeq++
    }

    fun bumpControlsTimer() {
        controlsVisible = true
        interactionNonce++
    }

    fun enterFullscreen() {
        isFullscreen = true
        controlsVisible = true
        interactionNonce++
    }

    fun exitFullscreen() {
        isFullscreen = false
        controlsVisible = true
    }

    // Back button exits Full-Screen first instead of closing the app
    BackHandler(enabled = isFullscreen) {
        exitFullscreen()
    }

    // Immersive system-bar control with safe split-screen & dispose restoration
    FullscreenSystemBarsEffect(
        isFullscreen = isFullscreen,
        darkTheme = themeMode == ThemeMode.MATTE_SLATE,
    )

    // Auto-hide controls after 3,000 ms of inactivity strictly while playing in Full-Screen.
    // Automatically cancelled on exit, dispose, pause, hide, or any user interaction.
    LaunchedEffect(isFullscreen, controlsVisible, uiState.isPlaying, interactionNonce) {
        if (isFullscreen && controlsVisible && uiState.isPlaying) {
            delay(FULLSCREEN_CONTROLS_TIMEOUT_MS)
            controlsVisible = false
        }
    }

    // Gently reveal controls when playback pauses in Full-Screen so the user isn't lost
    LaunchedEffect(isFullscreen, uiState.isPlaying) {
        if (isFullscreen && wasPlayingInFullscreen && !uiState.isPlaying) {
            controlsVisible = true
        }
        wasPlayingInFullscreen = uiState.isPlaying
    }

    LaunchedEffect(gestureFeedbackSeq) {
        if (gestureFeedbackSeq > 0 && gestureFeedbackText != null) {
            delay(750L)
            gestureFeedbackText = null
        }
    }

    LaunchedEffect(uiState.bridgeEventSeq) {
        val message = uiState.bridgeEventMessage
        if (uiState.bridgeEventSeq > 0L && !message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
        }
    }

    val systemBarPadModifier = if (isFullscreen) {
        Modifier
    } else {
        Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
    }

    Scaffold(
        containerColor = colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = if (isFullscreen) {
                    Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 140.dp)
                } else {
                    Modifier
                },
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .then(systemBarPadModifier),
    ) { innerPadding ->
        // Responsive layout adapts cleanly between split-screen top half, floating windows, and full screen
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background)
                .padding(innerPadding),
        ) {
            val compactMode = maxHeight < 540.dp || maxWidth < 360.dp
            val boardPad = when {
                isFullscreen -> 0.dp
                compactMode -> 4.dp
                else -> 8.dp
            }

            // Main content layer — NotebookPageView / WhiteboardCanvas stays in the EXACT same
            // Compose slot across Normal <-> Full-Screen so scroll, zoom, and playback state persist.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .fullscreenGestures(
                        enabled = isFullscreen,
                        onSingleTap = {
                            if (controlsVisible) {
                                controlsVisible = false
                            } else {
                                bumpControlsTimer()
                            }
                        },
                        onDoubleTapLeft = {
                            val total = uiState.totalSteps
                            if (total > 0) {
                                val prevIdx = uiState.currentStepIndex
                                controller.previousStep()
                                val label = if (prevIdx <= 0) {
                                    "Restarted Step 1"
                                } else {
                                    "« Step $prevIdx"
                                }
                                showGestureFeedback(label)
                                if (controlsVisible) interactionNonce++
                            }
                        },
                        onDoubleTapRight = {
                            val total = uiState.totalSteps
                            if (total > 0) {
                                val curIdx = uiState.currentStepIndex
                                if (curIdx >= total - 1) {
                                    showGestureFeedback("Last step")
                                } else {
                                    controller.nextStep()
                                    showGestureFeedback("Step ${curIdx + 2} »")
                                }
                                if (controlsVisible) interactionNonce++
                            }
                        },
                        onDoubleTapCenter = {
                            if (uiState.lesson?.isNotebookMode != true && isCanvasZoomed) {
                                resetViewTrigger++
                                showGestureFeedback("View reset")
                                if (controlsVisible) interactionNonce++
                            } else {
                                if (controlsVisible) {
                                    controlsVisible = false
                                } else {
                                    bumpControlsTimer()
                                }
                            }
                        },
                        onLongPress = {
                            if (uiState.isPlaying) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                controller.pause(eventMessage = null)
                                controlsVisible = true
                                showGestureFeedback("Paused")
                            }
                        },
                    ),
            ) {
                AnimatedVisibility(
                    visible = !isFullscreen,
                    enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(160)) + shrinkVertically(tween(200)),
                ) {
                    Column {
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
                            onEnterFullscreen = ::enterFullscreen,
                        )
                        HorizontalDivider(color = colorScheme.outlineVariant)
                    }
                }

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
                        fullScreen = isFullscreen,
                        controlsVisible = controlsVisible,
                        resetViewTrigger = resetViewTrigger,
                        onAnyDiagramManualZoomChanged = { zoomed -> isDiagramZoomed = zoomed },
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
                        fullScreen = isFullscreen,
                        controlsVisible = controlsVisible,
                        resetViewTrigger = resetViewTrigger,
                        onTransformedChanged = { transformed -> isCanvasZoomed = transformed },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = boardPad, vertical = boardPad),
                    )
                }

                AnimatedVisibility(
                    visible = !isFullscreen,
                    enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(160)) + shrinkVertically(tween(200)),
                ) {
                    Column {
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

            // Full-Screen floating overlays (above background gesture detector so button taps never pass through)
            if (isFullscreen) {
                val scrimColor = if (palette.isDark) {
                    Color.Black.copy(alpha = 0.28f)
                } else {
                    palette.inkMain.copy(alpha = 0.22f)
                }
                val scrimBorder = if (palette.isDark) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    palette.inkMain.copy(alpha = 0.16f)
                }
                val controlInk = palette.inkMain
                val controlsAlpha = if (uiState.isPlaying) 1f else 0.88f

                // Top-right minimal translucent controls: Theme toggle + Exit Fullscreen
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.92f),
                    exit = fadeOut(tween(240)) + scaleOut(tween(240), targetScale = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(top = 10.dp, end = 12.dp)
                        .alpha(controlsAlpha),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(scrimColor)
                                .border(0.75.dp, scrimBorder, CircleShape),
                        ) {
                            IconButton(
                                onClick = {
                                    onCycleTheme()
                                    bumpControlsTimer()
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = if (themeMode == ThemeMode.WARM_PAPER) {
                                        AppIcons.Moon
                                    } else {
                                        AppIcons.Sun
                                    },
                                    contentDescription = if (themeMode == ThemeMode.WARM_PAPER) {
                                        "Switch to Matte Slate"
                                    } else {
                                        "Switch to Warm Paper"
                                    },
                                    tint = controlInk,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(scrimColor)
                                .border(0.75.dp, scrimBorder, CircleShape),
                        ) {
                            IconButton(
                                onClick = ::exitFullscreen,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.ExitFullscreen,
                                    contentDescription = "Exit full-screen",
                                    tint = controlInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Centered brief feedback chip for double-tap / long-press gestures
                AnimatedVisibility(
                    visible = gestureFeedbackText != null,
                    enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.9f),
                    exit = fadeOut(tween(260)),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(scrimColor)
                            .border(0.75.dp, scrimBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = gestureFeedbackText.orEmpty(),
                            fontFamily = UiFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = controlInk,
                        )
                    }
                }

                // Bottom subtle floating karaoke caption chip + auto-hiding translucent control pill
                val currentStep = uiState.currentStep
                val captionBottomOffset by animateDpAsState(
                    targetValue = if (controlsVisible) 54.dp else 4.dp,
                    animationSpec = tween(220),
                    label = "captionBottomOffset",
                )

                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .displayCutoutPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                ) {
                    if (currentStep != null) {
                        FloatingCaptionChip(
                            words = currentStep.words,
                            narration = currentStep.narration,
                            positionMs = uiState.currentPositionMs,
                            compactMode = compactMode,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = captionBottomOffset)
                                .widthIn(max = 460.dp),
                        )
                    }

                    AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.94f),
                        exit = fadeOut(tween(240)) + scaleOut(tween(240), targetScale = 0.94f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .alpha(controlsAlpha),
                    ) {
                        val speedLabel = when {
                            kotlin.math.abs(uiState.playbackSpeed - 1.0f) < 0.05f -> "1×"
                            kotlin.math.abs(uiState.playbackSpeed - 1.5f) < 0.05f -> "1.5×"
                            kotlin.math.abs(uiState.playbackSpeed - 1.25f) < 0.05f -> "1.25×"
                            else -> "0.75×"
                        }
                        val pillNoOpInteraction = remember { MutableInteractionSource() }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(scrimColor)
                                .border(0.75.dp, scrimBorder, RoundedCornerShape(999.dp))
                                // Swallow dead-space taps inside pill so they reset timer instead of toggling off
                                .clickable(
                                    interactionSource = pillNoOpInteraction,
                                    indication = null,
                                ) { bumpControlsTimer() }
                                .padding(horizontal = 8.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    controller.togglePlayPause()
                                    bumpControlsTimer()
                                },
                                enabled = uiState.totalSteps > 0,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = if (uiState.isPlaying) AppIcons.Pause else AppIcons.Play,
                                    contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                    tint = controlInk,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            TextButton(
                                onClick = {
                                    controller.cycleSpeed()
                                    bumpControlsTimer()
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text(
                                    text = speedLabel,
                                    fontFamily = UiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = controlInk,
                                )
                            }

                            if (isAnyManuallyZoomed) {
                                Surface(
                                    onClick = {
                                        resetViewTrigger++
                                        showGestureFeedback("View reset")
                                        bumpControlsTimer()
                                    },
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.ZoomReset,
                                            contentDescription = "Reset View",
                                            tint = controlInk,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = "Reset",
                                            fontFamily = UiFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = controlInk,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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
