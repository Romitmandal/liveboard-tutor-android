package com.romit.liveboardtutor.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import com.romit.liveboardtutor.data.BridgePreferences
import com.romit.liveboardtutor.data.BridgeStateSnapshot
import com.romit.liveboardtutor.data.Lesson
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.LessonStep
import com.romit.liveboardtutor.data.TutorUiState
import com.romit.liveboardtutor.data.collectPreviousStepElements
import com.romit.liveboardtutor.data.isElementVisibleAt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class TutorController(
    context: Context,
    private val repository: LessonRepository,
    private val preferences: BridgePreferences,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val eventSeq = AtomicLong(0L)

    private val _uiState = MutableStateFlow(
        TutorUiState(playbackSpeed = preferences.playbackSpeed)
    )
    val uiState: StateFlow<TutorUiState> = _uiState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var preparedAudioFile: String? = null
    private var tickerJob: Job? = null
    private var virtualElapsedMs: Double = 0.0
    private var lastTickUptimeMs: Long = 0L
    private var audioFocusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pauseInternal(notice = null)
        }
    }

    init {
        val demo = repository.ensureDemoLessonExists()
        val initialId = preferences.lastLessonId
        val initialLesson = initialId?.let { repository.loadLesson(it) } ?: demo
        loadLessonInternal(
            lesson = initialLesson,
            startStepIndex = 0,
            autoPlay = false,
            eventMessage = null,
        )
    }

    fun snapshotState(): BridgeStateSnapshot {
        val state = _uiState.value
        val lesson = state.lesson
        val step = state.currentStep
        return BridgeStateSnapshot(
            lessonId = lesson?.lessonId.orEmpty(),
            title = lesson?.title.orEmpty(),
            currentStepIndex = state.currentStepIndex,
            totalSteps = lesson?.steps?.size ?: 0,
            isPlaying = state.isPlaying,
            visibleElementIds = state.visibleElementIds,
            stepId = step?.id.orEmpty(),
            stepLabel = step?.label.orEmpty(),
            progress = state.stepProgress,
            positionMs = state.currentPositionMs,
        )
    }

    fun loadLesson(
        lesson: Lesson,
        startStepIndex: Int = 0,
        autoPlay: Boolean = true,
        eventMessage: String? = null,
    ): BridgeStateSnapshot {
        runOnMainSync {
            loadLessonInternal(lesson, startStepIndex, autoPlay, eventMessage)
        }
        return snapshotState()
    }

    /**
     * Refreshes the active lesson after POST /insert-step. If [jumpToStep] is true,
     * jumps straight to [insertedStepIndex] (and plays if [autoPlay] is true).
     */
    fun applyInsertedStep(
        updatedLesson: Lesson,
        insertedStepIndex: Int,
        jumpToStep: Boolean,
        autoPlay: Boolean,
        eventMessage: String? = null,
    ): BridgeStateSnapshot {
        runOnMainSync {
            val current = _uiState.value
            val isSameLesson = current.lesson?.lessonId == updatedLesson.lessonId
            if (!isSameLesson || jumpToStep) {
                loadLessonInternal(
                    lesson = updatedLesson,
                    startStepIndex = insertedStepIndex,
                    autoPlay = autoPlay,
                    eventMessage = eventMessage,
                )
            } else {
                val adjustedIndex = if (insertedStepIndex <= current.currentStepIndex) {
                    (current.currentStepIndex + 1).coerceAtMost(updatedLesson.steps.lastIndex.coerceAtLeast(0))
                } else {
                    current.currentStepIndex.coerceAtMost(updatedLesson.steps.lastIndex.coerceAtLeast(0))
                }
                val step = updatedLesson.steps.getOrNull(adjustedIndex)
                val visible = if (step != null) {
                    computeVisibleElementIds(
                        updatedLesson,
                        adjustedIndex,
                        step,
                        current.currentPositionMs,
                        current.durationMs,
                        current.isPlaying,
                    )
                } else {
                    emptyList()
                }
                _uiState.value = current.copy(
                    lesson = updatedLesson,
                    currentStepIndex = adjustedIndex,
                    visibleElementIds = visible,
                    bridgeEventMessage = eventMessage,
                    bridgeEventSeq = if (eventMessage != null) eventSeq.incrementAndGet() else current.bridgeEventSeq,
                )
            }
        }
        return snapshotState()
    }

    fun pause(eventMessage: String? = null): BridgeStateSnapshot {
        runOnMainSync {
            pauseInternal(eventMessage)
        }
        return snapshotState()
    }

    fun resume(eventMessage: String? = null): BridgeStateSnapshot {
        runOnMainSync {
            resumeInternal(eventMessage)
        }
        return snapshotState()
    }

    fun togglePlayPause() {
        runOnMainSync {
            if (_uiState.value.isPlaying) {
                pauseInternal(notice = null)
            } else {
                resumeInternal(notice = null)
            }
        }
    }

    fun replayStep() {
        runOnMainSync {
            val state = _uiState.value
            if (state.lesson == null || state.totalSteps == 0) return@runOnMainSync
            prepareAndStartStep(state.currentStepIndex, autoPlay = true, notice = null)
        }
    }

    fun goToStep(index: Int, autoPlay: Boolean = _uiState.value.isPlaying) {
        runOnMainSync {
            val lesson = _uiState.value.lesson ?: return@runOnMainSync
            if (lesson.steps.isEmpty()) return@runOnMainSync
            val target = index.coerceIn(0, lesson.steps.lastIndex)
            prepareAndStartStep(target, autoPlay = autoPlay, notice = null)
        }
    }

    fun nextStep() {
        runOnMainSync {
            val state = _uiState.value
            val lesson = state.lesson ?: return@runOnMainSync
            if (state.currentStepIndex < lesson.steps.lastIndex) {
                prepareAndStartStep(state.currentStepIndex + 1, autoPlay = state.isPlaying, notice = null)
            } else {
                pauseInternal(notice = null)
                updateProgressState(1f, state.durationMs, isPlaying = false)
            }
        }
    }

    fun previousStep() {
        runOnMainSync {
            val state = _uiState.value
            if (state.lesson == null) return@runOnMainSync
            if (state.stepProgress > 0.25f && state.currentStepIndex == 0) {
                prepareAndStartStep(0, autoPlay = state.isPlaying, notice = null)
            } else if (state.currentStepIndex > 0) {
                prepareAndStartStep(state.currentStepIndex - 1, autoPlay = state.isPlaying, notice = null)
            } else {
                prepareAndStartStep(0, autoPlay = state.isPlaying, notice = null)
            }
        }
    }

    fun seekTo(fraction: Float) {
        runOnMainSync {
            val state = _uiState.value
            val clamped = fraction.coerceIn(0f, 1f)
            val duration = state.durationMs.coerceAtLeast(1L)
            val targetMs = (clamped * duration).toLong()
            virtualElapsedMs = targetMs.toDouble()
            if (state.usingAudioFile) {
                mediaPlayer?.let { mp ->
                    runCatching { mp.seekTo((clamped * mp.duration.coerceAtLeast(1)).toInt()) }
                }
            }
            updateProgressState(clamped, targetMs, isPlaying = state.isPlaying)
        }
    }

    fun cycleSpeed(): Float {
        var newSpeed = _uiState.value.playbackSpeed
        runOnMainSync {
            val steps = listOf(0.75f, 1.0f, 1.25f, 1.5f)
            val currentIdx = steps.indexOfFirst { kotlin.math.abs(it - _uiState.value.playbackSpeed) < 0.05f }
            newSpeed = steps[(currentIdx + 1) % steps.size]
            preferences.playbackSpeed = newSpeed
            mediaPlayer?.let { mp ->
                if (_uiState.value.isPlaying) {
                    applyMediaPlayerSpeed(mp, newSpeed)
                }
            }
            _uiState.value = _uiState.value.copy(playbackSpeed = newSpeed)
        }
        return newSpeed
    }

    fun release() {
        runOnMainSync {
            stopTicker()
            releaseMediaPlayer()
            abandonAudioFocus()
        }
    }

    private fun loadLessonInternal(
        lesson: Lesson,
        startStepIndex: Int,
        autoPlay: Boolean,
        eventMessage: String?,
    ) {
        preferences.lastLessonId = lesson.lessonId
        val safeStep = if (lesson.steps.isEmpty()) 0 else startStepIndex.coerceIn(0, lesson.steps.lastIndex)
        _uiState.value = TutorUiState(
            lesson = lesson,
            currentStepIndex = safeStep,
            playbackSpeed = preferences.playbackSpeed,
            bridgeEventMessage = eventMessage,
            bridgeEventSeq = if (eventMessage != null) eventSeq.incrementAndGet() else _uiState.value.bridgeEventSeq,
        )
        if (lesson.steps.isEmpty()) {
            stopTicker()
            releaseMediaPlayer()
            return
        }
        prepareAndStartStep(safeStep, autoPlay = autoPlay, notice = eventMessage)
    }

    private fun prepareAndStartStep(stepIndex: Int, autoPlay: Boolean, notice: String?) {
        val state = _uiState.value
        val lesson = state.lesson ?: return
        val step = lesson.steps.getOrNull(stepIndex) ?: return

        stopTicker()
        releaseMediaPlayer()
        virtualElapsedMs = 0.0

        val audioFile: File? = repository.resolveMediaFile(lesson.lessonId, step.audioFile)
        val estimatedDuration = estimateDurationMs(step)

        var usingAudio = false
        var actualDuration = estimatedDuration
        var audioNote: String? = null

        if (audioFile != null) {
            val mp = createMediaPlayer(audioFile, stepIndex, lesson)
            if (mp != null) {
                mediaPlayer = mp
                preparedAudioFile = audioFile.absolutePath
                usingAudio = true
                actualDuration = mp.duration.toLong().coerceAtLeast(1000L)
            } else {
                audioNote = "Audio unreadable · timed playback"
            }
        } else if (!step.audioFile.isNullOrBlank()) {
            audioNote = "Timed mode · awaiting ${step.audioFile}"
        }

        val initialVisible = computeVisibleElementIds(lesson, stepIndex, step, 0L, actualDuration, autoPlay)
        _uiState.value = state.copy(
            lesson = lesson,
            currentStepIndex = stepIndex,
            stepProgress = 0f,
            currentPositionMs = 0L,
            durationMs = actualDuration,
            isPlaying = autoPlay,
            usingAudioFile = usingAudio,
            audioNote = audioNote,
            visibleElementIds = initialVisible,
            bridgeEventMessage = notice,
            bridgeEventSeq = if (notice != null) eventSeq.incrementAndGet() else state.bridgeEventSeq,
        )

        if (autoPlay) {
            if (usingAudio) {
                requestAudioFocus()
                mediaPlayer?.let { mp ->
                    applyMediaPlayerSpeed(mp, _uiState.value.playbackSpeed)
                    runCatching { mp.start() }.onFailure {
                        switchToTimedFallback(actualDuration, stepIndex, notice = "Audio failed · timed playback")
                        return
                    }
                }
            }
            startTicker()
        }
    }

    private fun pauseInternal(notice: String?) {
        stopTicker()
        mediaPlayer?.let { mp ->
            if (runCatching { mp.isPlaying }.getOrDefault(false)) {
                runCatching { mp.pause() }
            }
        }
        abandonAudioFocus()
        val state = _uiState.value
        val lesson = state.lesson
        val step = state.currentStep
        val visible = if (lesson != null && step != null) {
            computeVisibleElementIds(
                lesson,
                state.currentStepIndex,
                step,
                state.currentPositionMs,
                state.durationMs,
                isPlaying = false,
            )
        } else {
            emptyList()
        }
        _uiState.value = state.copy(
            isPlaying = false,
            visibleElementIds = visible,
            bridgeEventMessage = notice,
            bridgeEventSeq = if (notice != null) eventSeq.incrementAndGet() else state.bridgeEventSeq,
        )
    }

    private fun resumeInternal(notice: String?) {
        val state = _uiState.value
        val lesson = state.lesson ?: return
        if (lesson.steps.isEmpty()) return

        // If at the very end of the final step, replay from step 0; if at end of current step, replay step
        if (state.stepProgress >= 0.999f) {
            if (state.currentStepIndex >= lesson.steps.lastIndex) {
                prepareAndStartStep(0, autoPlay = true, notice = notice)
            } else {
                prepareAndStartStep(state.currentStepIndex + 1, autoPlay = true, notice = notice)
            }
            return
        }

        val step = state.currentStep ?: return
        val visible = computeVisibleElementIds(
            lesson,
            state.currentStepIndex,
            step,
            state.currentPositionMs,
            state.durationMs,
            isPlaying = true,
        )
        _uiState.value = state.copy(
            isPlaying = true,
            visibleElementIds = visible,
            bridgeEventMessage = notice,
            bridgeEventSeq = if (notice != null) eventSeq.incrementAndGet() else state.bridgeEventSeq,
        )

        if (state.usingAudioFile && mediaPlayer != null) {
            requestAudioFocus()
            mediaPlayer?.let { mp ->
                applyMediaPlayerSpeed(mp, _uiState.value.playbackSpeed)
                runCatching { mp.start() }.onFailure {
                    switchToTimedFallback(state.durationMs, state.currentStepIndex, notice = "Audio failed · timed playback")
                    return
                }
            }
        }
        startTicker()
    }

    private fun switchToTimedFallback(durationMs: Long, stepIndex: Int, notice: String) {
        releaseMediaPlayer()
        val state = _uiState.value
        val progress = state.stepProgress.coerceIn(0f, 1f)
        virtualElapsedMs = (progress * durationMs).toDouble()
        _uiState.value = state.copy(
            currentStepIndex = stepIndex,
            usingAudioFile = false,
            audioNote = notice,
            isPlaying = true,
        )
        startTicker()
    }

    private fun startTicker() {
        stopTicker()
        lastTickUptimeMs = SystemClock.elapsedRealtime()
        tickerJob = scope.launch {
            while (isActive) {
                val state = _uiState.value
                if (!state.isPlaying) break
                val lesson = state.lesson ?: break
                val step = state.currentStep ?: break

                val mp = mediaPlayer
                if (state.usingAudioFile && mp != null) {
                    val duration = mp.duration.coerceAtLeast(1)
                    val pos = runCatching { mp.currentPosition }.getOrDefault(0).coerceIn(0, duration)
                    val frac = (pos.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    updateProgressState(frac, pos.toLong(), isPlaying = true)
                } else {
                    val now = SystemClock.elapsedRealtime()
                    val deltaMs = (now - lastTickUptimeMs).coerceIn(0L, 120L)
                    lastTickUptimeMs = now
                    virtualElapsedMs += deltaMs * state.playbackSpeed.toDouble()
                    val duration = state.durationMs.coerceAtLeast(1L).toDouble()
                    val posMs = virtualElapsedMs.toLong().coerceIn(0L, state.durationMs.coerceAtLeast(1L))
                    val frac = (virtualElapsedMs / duration).toFloat().coerceIn(0f, 1f)
                    if (frac >= 1f) {
                        onStepCompleted(state.currentStepIndex, lesson, step)
                        break
                    } else {
                        updateProgressState(frac, posMs, isPlaying = true)
                    }
                }
                delay(16L)
            }
        }
    }

    private fun onStepCompleted(completedStepIndex: Int, lesson: Lesson, @Suppress("UNUSED_PARAMETER") step: LessonStep) {
        stopTicker()
        if (completedStepIndex < lesson.steps.lastIndex) {
            prepareAndStartStep(completedStepIndex + 1, autoPlay = true, notice = null)
        } else {
            abandonAudioFocus()
            updateProgressState(1f, _uiState.value.durationMs, isPlaying = false)
        }
    }

    private fun updateProgressState(progress: Float, positionMs: Long, isPlaying: Boolean) {
        val state = _uiState.value
        val lesson = state.lesson
        val step = state.currentStep
        val visible = if (lesson != null && step != null) {
            computeVisibleElementIds(lesson, state.currentStepIndex, step, positionMs, state.durationMs, isPlaying)
        } else {
            emptyList()
        }
        if (state.stepProgress == progress &&
            state.currentPositionMs == positionMs &&
            state.isPlaying == isPlaying &&
            state.visibleElementIds == visible
        ) {
            return
        }
        _uiState.value = state.copy(
            stepProgress = progress,
            currentPositionMs = positionMs,
            isPlaying = isPlaying,
            visibleElementIds = visible,
        )
    }

    private fun computeVisibleElementIds(
        lesson: Lesson,
        stepIndex: Int,
        step: LessonStep,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
    ): List<String> {
        val previous = collectPreviousStepElements(lesson.steps, stepIndex).map { it.id }
        val current = step.elements
            .filter { isElementVisibleAt(positionMs, durationMs, isPlaying, it, step) }
            .map { it.id }
        return previous + current
    }

    private fun createMediaPlayer(file: File, stepIndex: Int, lesson: Lesson): MediaPlayer? {
        return runCatching {
            MediaPlayer().apply {
                setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    val currentState = _uiState.value
                    if (currentState.currentStepIndex == stepIndex && currentState.lesson?.lessonId == lesson.lessonId) {
                        val currentStep = currentState.currentStep
                        if (currentStep != null) {
                            onStepCompleted(stepIndex, lesson, currentStep)
                        }
                    }
                }
                setOnErrorListener { _, _, _ ->
                    val currentState = _uiState.value
                    if (currentState.isPlaying) {
                        switchToTimedFallback(
                            currentState.durationMs.coerceAtLeast(3500L),
                            stepIndex,
                            notice = "Audio error · timed playback",
                        )
                    }
                    true
                }
            }
        }.getOrNull()
    }

    private fun applyMediaPlayerSpeed(mp: MediaPlayer, speed: Float) {
        runCatching {
            val params = mp.playbackParams
            params.speed = speed.coerceIn(0.5f, 2.0f)
            mp.playbackParams = params
        }
    }

    private fun releaseMediaPlayer() {
        mediaPlayer?.let { mp ->
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        preparedAudioFile = null
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun requestAudioFocus() {
        val manager = audioManager ?: return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        audioFocusRequest = request
        runCatching { manager.requestAudioFocus(request) }
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        audioFocusRequest?.let { req ->
            runCatching { manager.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
    }

    private fun estimateDurationMs(step: LessonStep): Long {
        step.durationMs?.let { if (it > 0L) return it }
        val words = step.narration.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        if (words <= 0) return 6000L
        // ~2.2 words/sec natural Hinglish/English tutor pacing, minimum 6 seconds
        val computed = ((words / 2.2) * 1000.0).toLong()
        return computed.coerceIn(6000L, 22000L)
    }

    private fun runOnMainSync(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
            return
        }
        val latch = CountDownLatch(1)
        mainHandler.post {
            try {
                action()
            } finally {
                latch.countDown()
            }
        }
        latch.await(1500L, TimeUnit.MILLISECONDS)
    }
}
