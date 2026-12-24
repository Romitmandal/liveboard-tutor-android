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
import com.romit.liveboardtutor.data.ElementPacing
import com.romit.liveboardtutor.data.Lesson
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.LessonStep
import com.romit.liveboardtutor.data.TutorUiState
import com.romit.liveboardtutor.data.collectNotebookStepSlice
import com.romit.liveboardtutor.data.collectPreviousStepElements
import com.romit.liveboardtutor.data.isElementVisibleAt
import com.romit.liveboardtutor.data.resolveStepBlocksForNotebook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Immutable master clock anchor read directly from WhiteboardCanvas's withFrameNanos loop.
 * Keeps pen strokes silky smooth between MediaPlayer.currentPosition polls without drifting
 * or triggering Compose recompositions on every frame.
 */
data class PlaybackClockAnchor(
    val basePositionMs: Long = 0L,
    val anchorNanos: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isPlaying: Boolean = false,
    val isDwelling: Boolean = false,
    val revision: Int = 0,
) {
    fun sampleAtNanos(nowNanos: Long): Long {
        val safeDuration = durationMs.coerceAtLeast(0L)
        if (isDwelling) return safeDuration
        if (!isPlaying) return basePositionMs.coerceIn(0L, safeDuration)
        val deltaMs = ((nowNanos - anchorNanos) / 1_000_000.0)
            .coerceIn(0.0, 220.0) * playbackSpeed.toDouble()
        return (basePositionMs + deltaMs).toLong().coerceIn(0L, safeDuration)
    }
}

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
    private val clockRevisionCounter = AtomicInteger(0)

    private val _uiState = MutableStateFlow(
        TutorUiState(playbackSpeed = preferences.playbackSpeed)
    )
    val uiState: StateFlow<TutorUiState> = _uiState.asStateFlow()

    @Volatile
    var clockAnchor: PlaybackClockAnchor = PlaybackClockAnchor()
        private set

    private var mediaPlayer: MediaPlayer? = null
    private var preparedAudioFile: String? = null
    private val prepareGeneration = AtomicInteger(0)
    private var isAudioPrepared: Boolean = false
    private var pendingPlayWhenPrepared: Boolean = false
    private var pendingSeekFraction: Float? = null
    private var tickerJob: Job? = null
    private var dwellJob: Job? = null
    private var isDwelling: Boolean = false
    private var virtualElapsedMs: Double = 0.0
    private var lastTickUptimeMs: Long = 0L
    private var lastUiEmitUptimeMs: Long = 0L
    private var audioFocusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pauseInternal(notice = null)
        }
    }

    init {
        repository.ensureDemoLessonExists()
        val notebookDemo = repository.ensureNotebookDemoExists()
        val initialId = preferences.lastLessonId
        val initialLesson = initialId?.let { repository.loadLesson(it) } ?: notebookDemo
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
                if (isDwelling && adjustedIndex != current.currentStepIndex) {
                    cancelDwell()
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
                        isDwelling,
                    )
                } else {
                    emptyList()
                }
                _uiState.value = current.copy(
                    lesson = updatedLesson,
                    currentStepIndex = adjustedIndex,
                    isDwelling = isDwelling,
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
                cancelDwell()
                pauseInternal(notice = null)
                val rev = clockRevisionCounter.incrementAndGet()
                publishClockAnchor(
                    basePositionMs = state.durationMs,
                    durationMs = state.durationMs,
                    isPlaying = false,
                    isDwellingNow = false,
                    revision = rev,
                )
                updateProgressState(1f, state.durationMs, isPlaying = false, isDwellingNow = false, revision = rev)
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
            val wasDwelling = isDwelling
            cancelDwell()

            val clamped = fraction.coerceIn(0f, 1f)
            val duration = state.durationMs.coerceAtLeast(1L)
            val targetMs = (clamped * duration).toLong()
            virtualElapsedMs = targetMs.toDouble()
            lastTickUptimeMs = SystemClock.elapsedRealtime()

            val mp = mediaPlayer
            if (state.usingAudioFile && mp != null) {
                if (!isAudioPrepared) {
                    pendingSeekFraction = clamped
                } else {
                    val mpDuration = runCatching { mp.duration }.getOrDefault(duration.toInt()).coerceAtLeast(1)
                    runCatching { mp.seekTo((clamped * mpDuration).toInt()) }
                    // If the user scrubbed backward while playing during post-step dwell, restart audio cleanly
                    if (wasDwelling && state.isPlaying && clamped < 0.995f) {
                        requestAudioFocus()
                        runCatching { mp.start() }
                        if (kotlin.math.abs(state.playbackSpeed - 1.0f) >= 0.01f) {
                            applyMediaPlayerSpeed(mp, state.playbackSpeed)
                        }
                    }
                }
            }

            val rev = clockRevisionCounter.incrementAndGet()
            publishClockAnchor(
                basePositionMs = targetMs,
                durationMs = duration,
                isPlaying = state.isPlaying,
                isDwellingNow = false,
                revision = rev,
            )
            updateProgressState(clamped, targetMs, isPlaying = state.isPlaying, isDwellingNow = false, revision = rev)

            if (wasDwelling && state.isPlaying && clamped < 0.995f) {
                startTicker()
            }
        }
    }

    fun cycleSpeed(): Float {
        var newSpeed = _uiState.value.playbackSpeed
        runOnMainSync {
            val steps = listOf(0.75f, 1.0f, 1.25f, 1.5f)
            val currentIdx = steps.indexOfFirst { kotlin.math.abs(it - _uiState.value.playbackSpeed) < 0.05f }
            newSpeed = steps[(currentIdx + 1) % steps.size]
            preferences.playbackSpeed = newSpeed
            val state = _uiState.value
            val sampledNow = clockAnchor.sampleAtNanos(System.nanoTime())
            mediaPlayer?.let { mp ->
                if (isAudioPrepared && state.isPlaying && !isDwelling) {
                    applyMediaPlayerSpeed(mp, newSpeed)
                }
            }
            val rev = clockRevisionCounter.incrementAndGet()
            publishClockAnchor(
                basePositionMs = sampledNow,
                durationMs = state.durationMs,
                isPlaying = state.isPlaying,
                isDwellingNow = isDwelling,
                playbackSpeed = newSpeed,
                revision = rev,
            )
            _uiState.value = state.copy(playbackSpeed = newSpeed, clockRevision = rev)
        }
        return newSpeed
    }

    fun release() {
        runOnMainSync {
            stopTicker()
            cancelDwell()
            releaseMediaPlayer()
            abandonAudioFocus()
            scope.cancel()
        }
    }

    private fun loadLessonInternal(
        lesson: Lesson,
        startStepIndex: Int,
        autoPlay: Boolean,
        eventMessage: String?,
    ) {
        cancelDwell()
        preferences.lastLessonId = lesson.lessonId
        val safeStep = if (lesson.steps.isEmpty()) 0 else startStepIndex.coerceIn(0, lesson.steps.lastIndex)
        val rev = clockRevisionCounter.incrementAndGet()
        publishClockAnchor(
            basePositionMs = 0L,
            durationMs = 0L,
            isPlaying = false,
            isDwellingNow = false,
            revision = rev,
        )
        _uiState.value = TutorUiState(
            lesson = lesson,
            currentStepIndex = safeStep,
            playbackSpeed = preferences.playbackSpeed,
            bridgeEventMessage = eventMessage,
            bridgeEventSeq = if (eventMessage != null) eventSeq.incrementAndGet() else _uiState.value.bridgeEventSeq,
            clockRevision = rev,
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
        cancelDwell()
        releaseMediaPlayer()
        virtualElapsedMs = 0.0
        lastUiEmitUptimeMs = 0L

        val audioFile: File? = repository.resolveMediaFile(lesson.lessonId, step.audioFile)
        val estimatedDuration = estimateDurationMs(step)

        var usingAudio = false
        val actualDuration = estimatedDuration
        var audioNote: String? = null

        if (audioFile != null) {
            val gen = prepareGeneration.incrementAndGet()
            isAudioPrepared = false
            pendingPlayWhenPrepared = autoPlay
            pendingSeekFraction = null
            val mp = createMediaPlayerAsync(audioFile, lesson.lessonId, step.id, gen)
            if (mp != null) {
                mediaPlayer = mp
                preparedAudioFile = audioFile.absolutePath
                usingAudio = true
            } else {
                audioNote = "Audio unreadable · timed playback"
            }
        } else if (!step.audioFile.isNullOrBlank()) {
            audioNote = "Timed mode · awaiting ${step.audioFile}"
        }

        val initialVisible = computeVisibleElementIds(
            lesson, stepIndex, step, 0L, actualDuration, autoPlay, isDwellingNow = false
        )
        val rev = clockRevisionCounter.incrementAndGet()
        publishClockAnchor(
            basePositionMs = 0L,
            durationMs = actualDuration,
            isPlaying = autoPlay,
            isDwellingNow = false,
            playbackSpeed = state.playbackSpeed,
            revision = rev,
        )
        _uiState.value = state.copy(
            lesson = lesson,
            currentStepIndex = stepIndex,
            stepProgress = 0f,
            currentPositionMs = 0L,
            durationMs = actualDuration,
            isPlaying = autoPlay,
            isDwelling = false,
            usingAudioFile = usingAudio,
            audioNote = audioNote,
            visibleElementIds = initialVisible,
            bridgeEventMessage = notice,
            bridgeEventSeq = if (notice != null) eventSeq.incrementAndGet() else state.bridgeEventSeq,
            clockRevision = rev,
        )

        if (autoPlay && !usingAudio) {
            startTicker()
        }
    }

    private fun pauseInternal(notice: String?) {
        val state = _uiState.value
        val wasDwelling = isDwelling
        val exactPosMs = when {
            wasDwelling -> state.durationMs
            state.usingAudioFile && mediaPlayer != null && isAudioPrepared -> {
                runCatching { mediaPlayer?.currentPosition?.toLong() }.getOrNull()
                    ?.coerceIn(0L, state.durationMs.coerceAtLeast(1L))
                    ?: clockAnchor.sampleAtNanos(System.nanoTime())
            }
            else -> clockAnchor.sampleAtNanos(System.nanoTime())
        }
        val exactFrac = if (state.durationMs > 0L) {
            (exactPosMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            state.stepProgress
        }

        pendingPlayWhenPrepared = false
        stopTicker()
        // Cancel pending dwell timer cleanly while keeping the completed board visible
        dwellJob?.cancel()
        dwellJob = null

        mediaPlayer?.let { mp ->
            if (isAudioPrepared && runCatching { mp.isPlaying }.getOrDefault(false)) {
                runCatching { mp.pause() }
            }
        }
        abandonAudioFocus()

        virtualElapsedMs = exactPosMs.toDouble()
        val rev = clockRevisionCounter.incrementAndGet()
        publishClockAnchor(
            basePositionMs = exactPosMs,
            durationMs = state.durationMs,
            isPlaying = false,
            isDwellingNow = wasDwelling,
            playbackSpeed = state.playbackSpeed,
            revision = rev,
        )

        val lesson = state.lesson
        val step = state.currentStep
        val visible = if (lesson != null && step != null) {
            computeVisibleElementIds(
                lesson,
                state.currentStepIndex,
                step,
                exactPosMs,
                state.durationMs,
                isPlaying = false,
                isDwellingNow = wasDwelling,
            )
        } else {
            emptyList()
        }
        _uiState.value = state.copy(
            stepProgress = exactFrac,
            currentPositionMs = exactPosMs,
            isPlaying = false,
            isDwelling = wasDwelling,
            visibleElementIds = visible,
            bridgeEventMessage = notice,
            bridgeEventSeq = if (notice != null) eventSeq.incrementAndGet() else state.bridgeEventSeq,
            clockRevision = rev,
        )
    }

    private fun resumeInternal(notice: String?) {
        val state = _uiState.value
        val lesson = state.lesson ?: return
        if (lesson.steps.isEmpty()) return

        // If at the end of a step (or paused during dwell), advance to next step or replay lesson
        if (state.stepProgress >= 0.999f || isDwelling) {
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
            isDwellingNow = false,
        )
        val rev = clockRevisionCounter.incrementAndGet()
        publishClockAnchor(
            basePositionMs = state.currentPositionMs,
            durationMs = state.durationMs,
            isPlaying = true,
            isDwellingNow = false,
            playbackSpeed = state.playbackSpeed,
            revision = rev,
        )
        _uiState.value = state.copy(
            isPlaying = true,
            isDwelling = false,
            visibleElementIds = visible,
            bridgeEventMessage = notice,
            bridgeEventSeq = if (notice != null) eventSeq.incrementAndGet() else state.bridgeEventSeq,
            clockRevision = rev,
        )

        if (state.usingAudioFile && mediaPlayer != null) {
            if (!isAudioPrepared) {
                pendingPlayWhenPrepared = true
                return
            }
            requestAudioFocus()
            mediaPlayer?.let { mp ->
                runCatching { mp.start() }.onFailure {
                    switchToTimedFallback(state.durationMs, state.currentStepIndex, notice = "Audio failed · timed playback")
                    return
                }
                val speed = _uiState.value.playbackSpeed
                if (kotlin.math.abs(speed - 1.0f) >= 0.01f) {
                    applyMediaPlayerSpeed(mp, speed)
                }
            }
        }
        startTicker()
    }

    private fun switchToTimedFallback(durationMs: Long, stepIndex: Int, notice: String) {
        releaseMediaPlayer()
        cancelDwell()
        val state = _uiState.value
        val progress = state.stepProgress.coerceIn(0f, 1f)
        virtualElapsedMs = (progress * durationMs).toDouble()
        val posMs = virtualElapsedMs.toLong().coerceIn(0L, durationMs.coerceAtLeast(1L))
        val rev = clockRevisionCounter.incrementAndGet()
        publishClockAnchor(
            basePositionMs = posMs,
            durationMs = durationMs,
            isPlaying = true,
            isDwellingNow = false,
            playbackSpeed = state.playbackSpeed,
            revision = rev,
        )
        _uiState.value = state.copy(
            currentStepIndex = stepIndex,
            usingAudioFile = false,
            audioNote = notice,
            isPlaying = true,
            isDwelling = false,
            clockRevision = rev,
        )
        startTicker()
    }

    private fun startTicker() {
        stopTicker()
        lastTickUptimeMs = SystemClock.elapsedRealtime()
        lastUiEmitUptimeMs = 0L
        tickerJob = scope.launch {
            while (isActive) {
                val state = _uiState.value
                if (!state.isPlaying || isDwelling) break
                val lesson = state.lesson ?: break
                val step = state.currentStep ?: break

                val nowUptime = SystemClock.elapsedRealtime()
                val nowNanos = System.nanoTime()
                val mp = mediaPlayer

                if (state.usingAudioFile && mp != null) {
                    if (!isAudioPrepared) {
                        delay(20L)
                        continue
                    }
                    val duration = state.durationMs.coerceAtLeast(1L)
                    val mpPos = runCatching { mp.currentPosition.toLong() }.getOrNull()
                    if (mpPos != null) {
                        val clampedPos = mpPos.coerceIn(0L, duration)
                        val displayed = clockAnchor.sampleAtNanos(nowNanos)
                        // Avoid tiny backward jitter between coarse MediaPlayer.currentPosition polls
                        val smoothedBase = if (clampedPos < displayed && (displayed - clampedPos) < 65L) {
                            displayed
                        } else {
                            clampedPos
                        }
                        clockAnchor = PlaybackClockAnchor(
                            basePositionMs = smoothedBase,
                            anchorNanos = nowNanos,
                            durationMs = duration,
                            playbackSpeed = state.playbackSpeed,
                            isPlaying = true,
                            isDwelling = false,
                            revision = clockAnchor.revision,
                        )
                        val frac = (smoothedBase.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                        if (nowUptime - lastUiEmitUptimeMs >= UI_EMIT_INTERVAL_MS) {
                            lastUiEmitUptimeMs = nowUptime
                            updateProgressState(frac, smoothedBase, isPlaying = true, isDwellingNow = false)
                        }
                    }
                } else {
                    val deltaMs = (nowUptime - lastTickUptimeMs).coerceIn(0L, 120L)
                    lastTickUptimeMs = nowUptime
                    virtualElapsedMs += deltaMs * state.playbackSpeed.toDouble()
                    val durationLong = state.durationMs.coerceAtLeast(1L)
                    val posMs = virtualElapsedMs.toLong().coerceIn(0L, durationLong)
                    val frac = (virtualElapsedMs / durationLong.toDouble()).toFloat().coerceIn(0f, 1f)
                    if (frac >= 1f) {
                        onStepCompleted(state.currentStepIndex, lesson, step)
                        break
                    } else {
                        clockAnchor = PlaybackClockAnchor(
                            basePositionMs = posMs,
                            anchorNanos = nowNanos,
                            durationMs = durationLong,
                            playbackSpeed = state.playbackSpeed,
                            isPlaying = true,
                            isDwelling = false,
                            revision = clockAnchor.revision,
                        )
                        if (nowUptime - lastUiEmitUptimeMs >= UI_EMIT_INTERVAL_MS) {
                            lastUiEmitUptimeMs = nowUptime
                            updateProgressState(frac, posMs, isPlaying = true, isDwellingNow = false)
                        }
                    }
                }
                delay(20L)
            }
        }
    }

    private fun onStepCompleted(completedStepIndex: Int, lesson: Lesson, step: LessonStep) {
        val current = _uiState.value
        if (current.currentStepIndex != completedStepIndex ||
            current.lesson?.lessonId != lesson.lessonId ||
            isDwelling
        ) {
            return
        }
        stopTicker()

        val durationMs = current.durationMs
        if (completedStepIndex < lesson.steps.lastIndex) {
            val dwellMs = step.dwellMs.coerceAtLeast(0L)
            if (dwellMs == 0L) {
                prepareAndStartStep(completedStepIndex + 1, autoPlay = true, notice = null)
                return
            }
            // Hold the finished board cleanly visible for dwellMs before auto-advancing
            isDwelling = true
            val rev = clockRevisionCounter.incrementAndGet()
            publishClockAnchor(
                basePositionMs = durationMs,
                durationMs = durationMs,
                isPlaying = true,
                isDwellingNow = true,
                playbackSpeed = current.playbackSpeed,
                revision = rev,
            )
            updateProgressState(1f, durationMs, isPlaying = true, isDwellingNow = true, revision = rev)

            dwellJob?.cancel()
            dwellJob = scope.launch {
                delay(dwellMs)
                val latest = _uiState.value
                if (!isActive || !isDwelling || !latest.isPlaying) return@launch
                if (latest.currentStepIndex != completedStepIndex || latest.lesson?.lessonId != lesson.lessonId) {
                    return@launch
                }
                isDwelling = false
                prepareAndStartStep(completedStepIndex + 1, autoPlay = true, notice = null)
            }
        } else {
            abandonAudioFocus()
            isDwelling = false
            val rev = clockRevisionCounter.incrementAndGet()
            publishClockAnchor(
                basePositionMs = durationMs,
                durationMs = durationMs,
                isPlaying = false,
                isDwellingNow = false,
                playbackSpeed = current.playbackSpeed,
                revision = rev,
            )
            updateProgressState(1f, durationMs, isPlaying = false, isDwellingNow = false, revision = rev)
        }
    }

    private fun updateProgressState(
        progress: Float,
        positionMs: Long,
        isPlaying: Boolean,
        isDwellingNow: Boolean,
        revision: Int = _uiState.value.clockRevision,
    ) {
        val state = _uiState.value
        val lesson = state.lesson
        val step = state.currentStep
        val visible = if (lesson != null && step != null) {
            computeVisibleElementIds(
                lesson,
                state.currentStepIndex,
                step,
                positionMs,
                state.durationMs,
                isPlaying,
                isDwellingNow,
            )
        } else {
            emptyList()
        }
        if (state.stepProgress == progress &&
            state.currentPositionMs == positionMs &&
            state.isPlaying == isPlaying &&
            state.isDwelling == isDwellingNow &&
            state.visibleElementIds == visible &&
            state.clockRevision == revision
        ) {
            return
        }
        _uiState.value = state.copy(
            stepProgress = progress,
            currentPositionMs = positionMs,
            isPlaying = isPlaying,
            isDwelling = isDwellingNow,
            visibleElementIds = visible,
            clockRevision = revision,
        )
    }

    private fun publishClockAnchor(
        basePositionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        isDwellingNow: Boolean,
        playbackSpeed: Float = _uiState.value.playbackSpeed,
        revision: Int = clockAnchor.revision,
    ) {
        clockAnchor = PlaybackClockAnchor(
            basePositionMs = basePositionMs,
            anchorNanos = System.nanoTime(),
            durationMs = durationMs,
            playbackSpeed = playbackSpeed,
            isPlaying = isPlaying,
            isDwelling = isDwellingNow,
            revision = revision,
        )
    }

    private fun computeVisibleElementIds(
        lesson: Lesson,
        stepIndex: Int,
        step: LessonStep,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        isDwellingNow: Boolean,
    ): List<String> {
        if (lesson.isNotebookMode) {
            val slice = collectNotebookStepSlice(lesson.steps, stepIndex)
            val ids = ArrayList<String>()
            for ((idx, s) in slice) {
                val blocks = resolveStepBlocksForNotebook(s)
                if (idx < stepIndex || isDwellingNow || (durationMs > 0L && positionMs >= durationMs)) {
                    blocks.forEach { ids.add(it.id) }
                } else {
                    val timings = ElementPacing.resolveStepBlockTimings(blocks, s, durationMs)
                    for (b in blocks) {
                        val t = timings[b.id] ?: continue
                        if (positionMs >= t.startMs && (isPlaying || positionMs > 0L)) {
                            ids.add(b.id)
                        }
                    }
                }
            }
            return ids
        }
        val previous = collectPreviousStepElements(lesson.steps, stepIndex).map { it.id }
        val current = step.elements
            .filter { isElementVisibleAt(positionMs, durationMs, isPlaying, it, step, isDwellingNow) }
            .map { it.id }
        return previous + current
    }

    private fun createMediaPlayerAsync(
        file: File,
        lessonId: String,
        stepId: String,
        generation: Int,
    ): MediaPlayer? {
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
                setOnPreparedListener { mp ->
                    val preparedAction: () -> Unit = {
                        val currentState = _uiState.value
                        if (generation != prepareGeneration.get() ||
                            mediaPlayer !== mp ||
                            currentState.lesson?.lessonId != lessonId ||
                            currentState.currentStep?.id != stepId
                        ) {
                            runCatching { mp.release() }
                        } else {
                            isAudioPrepared = true
                            val actualDuration = runCatching { mp.duration.toLong() }
                                .getOrDefault(currentState.durationMs)
                                .coerceAtLeast(100L)
                            val seekFrac = pendingSeekFraction
                            pendingSeekFraction = null
                            val startPosMs = if (seekFrac != null) {
                                val target = (seekFrac * actualDuration).toLong().coerceIn(0L, actualDuration)
                                runCatching { mp.seekTo(target.toInt()) }
                                target
                            } else {
                                currentState.currentPositionMs.coerceIn(0L, actualDuration)
                            }
                            val startFrac = (startPosMs.toFloat() / actualDuration.toFloat()).coerceIn(0f, 1f)
                            val shouldPlay = pendingPlayWhenPrepared && currentState.isPlaying
                            val rev = clockRevisionCounter.incrementAndGet()
                            publishClockAnchor(
                                basePositionMs = startPosMs,
                                durationMs = actualDuration,
                                isPlaying = shouldPlay,
                                isDwellingNow = false,
                                playbackSpeed = currentState.playbackSpeed,
                                revision = rev,
                            )
                            _uiState.value = currentState.copy(
                                durationMs = actualDuration,
                                currentPositionMs = startPosMs,
                                stepProgress = startFrac,
                                clockRevision = rev,
                            )
                            if (shouldPlay) {
                                requestAudioFocus()
                                runCatching { mp.start() }.onFailure {
                                    switchToTimedFallback(
                                        actualDuration,
                                        currentState.currentStepIndex,
                                        notice = "Audio failed · timed playback",
                                    )
                                }
                                if (mediaPlayer === mp) {
                                    val speed = _uiState.value.playbackSpeed
                                    if (kotlin.math.abs(speed - 1.0f) >= 0.01f) {
                                        applyMediaPlayerSpeed(mp, speed)
                                    }
                                    startTicker()
                                }
                            }
                        }
                    }
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        preparedAction()
                    } else {
                        mainHandler.post(preparedAction)
                    }
                }
                setOnCompletionListener {
                    val completeAction = {
                        val currentState = _uiState.value
                        val activeLesson = currentState.lesson
                        val activeStep = currentState.currentStep
                        if (generation == prepareGeneration.get() &&
                            activeLesson != null &&
                            activeStep != null &&
                            activeLesson.lessonId == lessonId &&
                            activeStep.id == stepId &&
                            currentState.isPlaying &&
                            !isDwelling
                        ) {
                            onStepCompleted(currentState.currentStepIndex, activeLesson, activeStep)
                        }
                    }
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        completeAction()
                    } else {
                        mainHandler.post(completeAction)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    val errorAction = {
                        val currentState = _uiState.value
                        if (generation == prepareGeneration.get() &&
                            currentState.lesson?.lessonId == lessonId &&
                            currentState.currentStep?.id == stepId
                        ) {
                            if (currentState.isPlaying) {
                                switchToTimedFallback(
                                    currentState.durationMs.coerceAtLeast(3500L),
                                    currentState.currentStepIndex,
                                    notice = "Audio error · timed playback",
                                )
                            } else {
                                releaseMediaPlayer()
                                _uiState.value = currentState.copy(
                                    usingAudioFile = false,
                                    audioNote = "Audio error · timed playback",
                                )
                            }
                        }
                    }
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        errorAction()
                    } else {
                        mainHandler.post(errorAction)
                    }
                    true
                }
                prepareAsync()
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
        prepareGeneration.incrementAndGet()
        isAudioPrepared = false
        pendingPlayWhenPrepared = false
        pendingSeekFraction = null
        mediaPlayer?.let { mp ->
            runCatching { mp.setOnPreparedListener(null) }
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

    private fun cancelDwell() {
        dwellJob?.cancel()
        dwellJob = null
        isDwelling = false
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

    companion object {
        private const val UI_EMIT_INTERVAL_MS = 40L
    }
}
