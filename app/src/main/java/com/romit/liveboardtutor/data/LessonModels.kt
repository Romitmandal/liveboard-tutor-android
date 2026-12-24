package com.romit.liveboardtutor.data

import androidx.compose.runtime.Immutable

enum class ElementType {
    BOX,
    ARROW,
    LINE,
    CIRCLE,
    ELLIPSE,
    TEXT,
    HIGHLIGHT,
    UNDERLINE,
    PATH,
    IMAGE;

    companion object {
        fun fromRaw(raw: String?): ElementType = when (raw?.trim()?.lowercase()) {
            "box", "rect", "rectangle", "card" -> BOX
            "arrow" -> ARROW
            "line", "connector" -> LINE
            "circle" -> CIRCLE
            "ellipse", "oval" -> ELLIPSE
            "text", "label", "equation" -> TEXT
            "highlight", "marker" -> HIGHLIGHT
            "underline" -> UNDERLINE
            "path", "freehand", "polyline", "curve" -> PATH
            "image", "img", "bitmap" -> IMAGE
            else -> BOX
        }
    }
}

@Immutable
data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

@Immutable
data class TimedWord(
    val w: String,
    val startMs: Long,
    val endMs: Long,
)

@Immutable
data class SpeechAnchor(
    val startWord: String? = null,
    val endWord: String? = null,
)

@Immutable
data class BoardElement(
    val id: String,
    val type: ElementType,
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
    val x1: Float = 0f,
    val y1: Float = 0f,
    val x2: Float = 0f,
    val y2: Float = 0f,
    val text: String? = null,
    val colorHex: String = "#2F5D8C",
    val fillColorHex: String? = null,
    val strokeWidth: Float = 3.2f,
    val fontSizeSp: Float? = null,
    val bold: Boolean = false,
    val dashed: Boolean = false,
    val imagePath: String? = null,
    val points: List<NormalizedPoint> = emptyList(),
    val startFrac: Float = 0f,
    val endFrac: Float = 1f,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val triggerWord: String? = null,
    val speechAnchor: SpeechAnchor? = null,
)

@Immutable
data class LessonStep(
    val id: String,
    val label: String,
    val narration: String,
    val audioFile: String? = null,
    val durationMs: Long? = null,
    val dwellMs: Long = DEFAULT_DWELL_MS,
    val clearPrevious: Boolean = false,
    val isDoubt: Boolean = false,
    val words: List<TimedWord> = emptyList(),
    val elements: List<BoardElement> = emptyList(),
)

@Immutable
data class Lesson(
    val lessonId: String,
    val title: String,
    val steps: List<LessonStep> = emptyList(),
    val rawJson: String = "",
)

@Immutable
data class StoredLessonSummary(
    val lessonId: String,
    val title: String,
    val stepCount: Int,
    val audioFileCount: Int,
    val updatedAtMs: Long,
)

enum class ServerRunState {
    STOPPED,
    STARTING,
    RUNNING,
    ERROR,
}

@Immutable
data class BridgeStatus(
    val state: ServerRunState = ServerRunState.STOPPED,
    val host: String = "127.0.0.1",
    val port: Int = BridgePreferences.DEFAULT_PORT,
    val errorMessage: String? = null,
    val lastEndpointHit: String? = null,
    val requestCount: Int = 0,
) {
    val pillText: String
        get() = when (state) {
            ServerRunState.RUNNING -> "Bridge ON :$port"
            ServerRunState.STARTING -> "Starting :$port"
            ServerRunState.STOPPED -> "Bridge OFF"
            ServerRunState.ERROR -> "Port :$port Error"
        }
}

data class BridgeStateSnapshot(
    val lessonId: String,
    val title: String,
    val currentStepIndex: Int,
    val totalSteps: Int,
    val isPlaying: Boolean,
    val visibleElementIds: List<String>,
    val stepId: String = "",
    val stepLabel: String = "",
    val progress: Float = 0f,
    val positionMs: Long = 0L,
)

data class TutorUiState(
    val lesson: Lesson? = null,
    val currentStepIndex: Int = 0,
    val stepProgress: Float = 0f,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isDwelling: Boolean = false,
    val usingAudioFile: Boolean = false,
    val audioNote: String? = null,
    val playbackSpeed: Float = 1.0f,
    val visibleElementIds: List<String> = emptyList(),
    val bridgeEventMessage: String? = null,
    val bridgeEventSeq: Long = 0L,
    val clockRevision: Int = 0,
) {
    val currentStep: LessonStep?
        get() = lesson?.steps?.getOrNull(currentStepIndex)

    val totalSteps: Int
        get() = lesson?.steps?.size ?: 0

    val previousCompletedElements: List<BoardElement>
        get() {
            val steps = lesson?.steps ?: return emptyList()
            if (currentStepIndex <= 0) return emptyList()
            return collectPreviousStepElements(steps, currentStepIndex)
        }
}

/**
 * Resolves an element's entry timestamp in milliseconds using ElementPacing
 * (explicit startMs -> speechAnchor.startWord / triggerWord with ~150ms lead-in -> startFrac).
 */
fun resolveElementStartMs(
    element: BoardElement,
    step: LessonStep,
    durationMs: Long,
): Long = ElementPacing.resolveStartMs(element, step, durationMs)

fun isElementVisibleAt(
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    element: BoardElement,
    step: LessonStep,
    isDwelling: Boolean = false,
): Boolean {
    if (isDwelling || (durationMs > 0L && currentPositionMs >= durationMs)) return true
    if (currentPositionMs <= 0L && !isPlaying) return false
    val startMs = ElementPacing.resolveStartMs(element, step, durationMs)
    return currentPositionMs >= startMs && (isPlaying || currentPositionMs > 0L)
}

fun collectPreviousStepElements(steps: List<LessonStep>, currentStepIndex: Int): List<BoardElement> {
    if (currentStepIndex <= 0 || steps.isEmpty()) return emptyList()
    val safeCurrent = currentStepIndex.coerceAtMost(steps.lastIndex)
    var startIndex = 0
    for (i in safeCurrent downTo 0) {
        if (steps[i].clearPrevious) {
            startIndex = i
            break
        }
    }
    if (startIndex >= safeCurrent) return emptyList()
    val result = ArrayList<BoardElement>()
    for (i in startIndex until safeCurrent) {
        result.addAll(steps[i].elements)
    }
    return result
}
