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

enum class BlockType {
    HEADING,
    SUBHEADING,
    PARAGRAPH,
    BULLET_LIST,
    DEFINITION,
    HIGHLIGHT_NOTE,
    EXAM_POINT,
    DIAGRAM,
    TABLE,
    VERSUS,
    MINDMAP,
    BRACE,
    DOODLE;

    companion object {
        fun fromRaw(raw: String?): BlockType = when (raw?.trim()?.lowercase()?.replace("-", "_")?.replace(" ", "_")) {
            "heading", "h1", "title" -> HEADING
            "subheading", "h2", "subtitle", "section" -> SUBHEADING
            "paragraph", "text", "body", "p" -> PARAGRAPH
            "bulletlist", "bullet_list", "bullets", "list", "ul" -> BULLET_LIST
            "definition", "def", "term" -> DEFINITION
            "highlightnote", "highlight_note", "highlight", "note", "callout" -> HIGHLIGHT_NOTE
            "exampoint", "exam_point", "examtrap", "exam_trap", "trap", "keypoint", "key_point", "tip" -> EXAM_POINT
            "diagram", "image", "figure", "img" -> DIAGRAM
            "table", "grid", "matrix" -> TABLE
            "versus", "vs", "compare", "comparison", "diff" -> VERSUS
            "mindmap", "mind_map", "tree", "hierarchy", "map" -> MINDMAP
            "brace", "curly_brace", "curlybrace", "group", "classification" -> BRACE
            "doodle", "icon", "sketch", "badge" -> DOODLE
            else -> PARAGRAPH
        }
    }
}

@Immutable
data class MindMapBranch(
    val label: String,
    val colorHex: String? = null,
    val children: List<String> = emptyList(),
)

/**
 * Timed interactive focus cue for a `diagram` block.
 * References a named anchor in [DiagramAnchorStore] (preferred) or optional inline `(x, y, w, h)`
 * in normalized `0..1` center-based image coordinates.
 */
@Immutable
data class DiagramFocusEvent(
    val anchor: String,
    val label: String? = null,
    val colorHex: String? = null,
    val zoom: Float? = null,
    val x: Float? = null,
    val y: Float? = null,
    val w: Float? = null,
    val h: Float? = null,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val startFrac: Float? = null,
    val endFrac: Float? = null,
    val speechAnchor: SpeechAnchor? = null,
)

@Immutable
data class NotebookListItem(
    val id: String,
    val text: String,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val startFrac: Float? = null,
    val endFrac: Float? = null,
    val speechAnchor: SpeechAnchor? = null,
    val emphasis: List<String>? = null,
)

@Immutable
data class NotebookBlock(
    val id: String,
    val type: BlockType,
    val text: String = "",
    val term: String? = null,
    val items: List<NotebookListItem> = emptyList(),
    val imagePath: String? = null,
    val caption: String? = null,
    val aspectRatio: Float = 1.45f,
    val colorHex: String? = null,
    val startFrac: Float = 0f,
    val endFrac: Float = 1f,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val speechAnchor: SpeechAnchor? = null,
    // v1.4.1 inline marker emphasis & rich teacher writing blocks (all optional/backward-compatible)
    val emphasis: List<String>? = null,
    val heading: String? = null,
    val headers: List<String>? = null,
    val rows: List<List<String>>? = null,
    val leftTitle: String? = null,
    val leftItems: List<String>? = null,
    val rightTitle: String? = null,
    val rightItems: List<String>? = null,
    val centerLabel: String? = null,
    val leftColor: String? = null,
    val rightColor: String? = null,
    val root: String? = null,
    val branches: List<MindMapBranch>? = null,
    val braceTitle: String? = null,
    val braceItems: List<String>? = null,
    val braceColor: String? = null,
    val icon: String? = null,
    // v1.4.2 interactive teaching diagram focus events (optional/backward-compatible)
    val focusEvents: List<DiagramFocusEvent>? = null,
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
    val blocks: List<NotebookBlock>? = null,
)

@Immutable
data class Lesson(
    val lessonId: String,
    val title: String,
    val steps: List<LessonStep> = emptyList(),
    val rawJson: String = "",
    val notebookVersion: Int = 0,
) {
    val isNotebookMode: Boolean
        get() = notebookVersion >= 1 || steps.any { !it.blocks.isNullOrEmpty() }
}

@Immutable
data class StoredLessonSummary(
    val lessonId: String,
    val title: String,
    val stepCount: Int,
    val audioFileCount: Int,
    val updatedAtMs: Long,
    val isNotebookMode: Boolean = false,
    val dirName: String = lessonId,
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

private val LEADING_STEP_NUMBER_REGEX = Regex("^(?:\\s*\\d+\\s*[.):-]\\s*)+")
private val LEADING_DOUBT_PREFIX_REGEX = Regex("^(?:\\s*doubt\\s*[·:\\-–—]?\\s*)+", RegexOption.IGNORE_CASE)

/**
 * Strips any leading step number / duplicate "Doubt ·" prefix for clean notebook doubt headers.
 */
fun formatDoubtMarkerLabel(rawLabel: String): String {
    val stripped = rawLabel
        .replace(LEADING_STEP_NUMBER_REGEX, "")
        .replace(LEADING_DOUBT_PREFIX_REGEX, "")
        .trim()
    return if (stripped.isNotEmpty()) "Doubt · $stripped" else "Doubt · Extra Note"
}

/**
 * Prevents duplicate numbering such as "5. 5. ..." or "Doubt · Doubt ..." inside step chips.
 */
fun formatStepChipLabel(index: Int, rawLabel: String, isDoubt: Boolean): String {
    val strippedNum = rawLabel.replace(LEADING_STEP_NUMBER_REGEX, "").trim()
    val base = strippedNum.ifEmpty { "Step ${index + 1}" }
    return if (isDoubt) {
        val cleanDoubt = base.replace(LEADING_DOUBT_PREFIX_REGEX, "").trim()
        if (cleanDoubt.isNotEmpty()) "${index + 1}. Doubt · $cleanDoubt" else "${index + 1}. Doubt"
    } else {
        "${index + 1}. $base"
    }
}

fun collectNotebookStepSlice(steps: List<LessonStep>, currentStepIndex: Int): List<Pair<Int, LessonStep>> {
    if (steps.isEmpty()) return emptyList()
    val safeCurrent = currentStepIndex.coerceIn(0, steps.lastIndex)
    var startIndex = 0
    for (i in safeCurrent downTo 0) {
        if (steps[i].clearPrevious) {
            startIndex = i
            break
        }
    }
    val slice = ArrayList<Pair<Int, LessonStep>>(safeCurrent - startIndex + 1)
    for (i in startIndex..safeCurrent) {
        slice.add(i to steps[i])
    }
    return slice
}

/**
 * Returns the blocks to render for a step in Notebook mode.
 * Synthesizes clean fallback blocks if an inserted step (e.g. POST /insert-step) carries only
 * legacy elements or narration text, so doubts never vanish on a Notebook page.
 */
fun resolveStepBlocksForNotebook(step: LessonStep): List<NotebookBlock> {
    val explicit = step.blocks
    if (!explicit.isNullOrEmpty()) return explicit
    val fallback = ArrayList<NotebookBlock>()
    val textElements = step.elements.filter { it.type == ElementType.TEXT && !it.text.isNullOrBlank() }
    if (step.label.isNotBlank() && textElements.isEmpty() && step.narration.isBlank()) {
        fallback.add(
            NotebookBlock(
                id = "${step.id}_fb_head",
                type = BlockType.SUBHEADING,
                text = step.label,
                startFrac = 0f,
                endFrac = 1f,
            )
        )
    } else if (textElements.isNotEmpty()) {
        val count = textElements.size
        textElements.forEachIndexed { idx, el ->
            fallback.add(
                NotebookBlock(
                    id = "${step.id}_fb_el_${el.id}",
                    type = if (idx == 0 && el.bold) BlockType.SUBHEADING else BlockType.PARAGRAPH,
                    text = el.text.orEmpty(),
                    colorHex = el.colorHex,
                    startFrac = el.startFrac,
                    endFrac = el.endFrac,
                    startMs = el.startMs,
                    endMs = el.endMs,
                    speechAnchor = el.speechAnchor,
                ).let { b ->
                    if (b.startMs == null && b.speechAnchor == null && b.startFrac == 0f && b.endFrac == 1f && count > 1) {
                        val s = idx.toFloat() / count.toFloat()
                        val e = (idx + 1).toFloat() / count.toFloat()
                        b.copy(startFrac = s, endFrac = e)
                    } else b
                }
            )
        }
    } else if (step.narration.isNotBlank()) {
        fallback.add(
            NotebookBlock(
                id = "${step.id}_fb_narration",
                type = if (step.isDoubt) BlockType.HIGHLIGHT_NOTE else BlockType.PARAGRAPH,
                text = step.narration.trim(),
                startFrac = 0f,
                endFrac = 1f,
            )
        )
    }
    val imgElements = step.elements.filter { it.type == ElementType.IMAGE && !it.imagePath.isNullOrBlank() }
    imgElements.forEachIndexed { idx, el ->
        fallback.add(
            NotebookBlock(
                id = "${step.id}_fb_img_${el.id}_$idx",
                type = BlockType.DIAGRAM,
                imagePath = el.imagePath,
                caption = el.text?.takeIf { it.isNotBlank() },
                startFrac = el.startFrac,
                endFrac = el.endFrac,
                startMs = el.startMs,
                endMs = el.endMs,
                speechAnchor = el.speechAnchor,
            )
        )
    }
    return fallback
}
