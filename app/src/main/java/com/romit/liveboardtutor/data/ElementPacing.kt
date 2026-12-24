package com.romit.liveboardtutor.data

import androidx.compose.animation.core.CubicBezierEasing
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * Smooth marker start/stop easing curve shared across all whiteboard renderers.
 */
val MarkerEasing = CubicBezierEasing(0.35f, 0f, 0.25f, 1f)

const val DEFAULT_DWELL_MS = 800L
const val CUE_LEAD_IN_MS = 150L
const val SHAPE_LABEL_REVEAL_THRESHOLD = 0.78f
const val SHAPE_PEN_LIFT_MS = 60L
const val ARROW_HEAD_DURATION_MS = 120L

private const val BOX_PEN_SPEED_DP_PER_SEC = 450f
private const val BOX_MIN_DURATION_MS = 600L
private const val BOX_MAX_DURATION_MS = 1400L

private const val ARROW_PEN_SPEED_DP_PER_SEC = 350f
private const val ARROW_MIN_DURATION_MS = 300L
private const val ARROW_MAX_DURATION_MS = 900L

private const val TEXT_MS_PER_CHAR = 45f
private const val TEXT_MIN_DURATION_MS = 350L
private const val TEXT_MAX_DURATION_MS = 1800L

private const val IMAGE_NATURAL_DURATION_MS = 600f
private const val IMAGE_MIN_DURATION_MS = 450L
private const val IMAGE_MAX_DURATION_MS = 900L

private val WORD_PUNCTUATION_REGEX = Regex("[^a-zA-Z0-9\\u0900-\\u097F]+")
private val WHITESPACE_REGEX = Regex("\\s+")

data class ElementTiming(
    val startMs: Long,
    val phraseEndMs: Long,
    val durationMs: Long,
    val labelStartMs: Long,
    val labelDurationMs: Long,
    val hasWordCue: Boolean,
)

data class ElementStageProgress(
    val outlineRawT: Float,
    val outlineEasedT: Float,
    val fillT: Float,
    val labelRawT: Float,
    val labelEasedT: Float,
    val arrowShaftT: Float,
    val arrowHeadT: Float,
)

data class WordSpanMatch(
    val startIndex: Int,
    val endIndex: Int,
    val startMs: Long,
    val endMs: Long,
)

data class BlockTiming(
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
    val hasWordCue: Boolean,
    val itemTimings: List<ItemTiming> = emptyList(),
)

data class ItemTiming(
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
)

object ElementPacing {

    fun normalizeWordToken(raw: String): String =
        raw.trim().lowercase().replace(WORD_PUNCTUATION_REGEX, "")

    /**
     * Resolves an element's entry timestamp (with ~150 ms lead-in when matched to a spoken word cue).
     * Priority:
     * 1) Explicit element.startMs
     * 2) element.speechAnchor.startWord matched in step.words
     * 3) element.triggerWord matched in step.words
     * 4) Fallback element.startFrac * durationMs
     */
    fun resolveStartMs(
        element: BoardElement,
        step: LessonStep,
        stepDurationMs: Long,
    ): Long = resolveStartInternal(element, step, stepDurationMs).first

    private fun resolveStartInternal(
        element: BoardElement,
        step: LessonStep,
        stepDurationMs: Long,
    ): Triple<Long, Boolean, WordSpanMatch?> {
        element.startMs?.let { explicit ->
            if (explicit >= 0L) return Triple(explicit, false, null)
        }

        val anchorStart = element.speechAnchor?.startWord?.takeIf { it.isNotBlank() }
        if (anchorStart != null && step.words.isNotEmpty()) {
            val match = findWordMatch(step.words, anchorStart, searchFrom = 0)
            if (match != null) {
                val leadStart = (match.startMs - CUE_LEAD_IN_MS).coerceAtLeast(0L)
                return Triple(leadStart, true, match)
            }
        }

        val trigger = element.triggerWord?.takeIf { it.isNotBlank() }
        if (trigger != null && step.words.isNotEmpty()) {
            val match = findWordMatch(step.words, trigger, searchFrom = 0)
            if (match != null) {
                val leadStart = (match.startMs - CUE_LEAD_IN_MS).coerceAtLeast(0L)
                return Triple(leadStart, true, match)
            }
        }

        val safeDuration = stepDurationMs.coerceAtLeast(1L)
        val fracStart = (element.startFrac.coerceIn(0f, 1f) * safeDuration).toLong()
        return Triple(fracStart, false, null)
    }

    /**
     * Computes hybrid constant-pen-speed draw timing:
     *   naturalMs  = pathLengthDp / penSpeedDpPerSec * 1000
     *   windowMs   = phraseEndMs - startMs
     *   durationMs = clamp(0.6 * naturalMs + 0.4 * windowMs, minMs, maxMs)
     */
    fun resolveTiming(
        element: BoardElement,
        step: LessonStep,
        stepDurationMs: Long,
        boardWidthDp: Float,
        boardHeightDp: Float,
    ): ElementTiming {
        val safeDuration = stepDurationMs.coerceAtLeast(1L)
        val (startMs, hasWordCue, startMatch) = resolveStartInternal(element, step, safeDuration)

        val phraseEndMs = resolvePhraseEndMs(
            element = element,
            step = step,
            safeStepDurationMs = safeDuration,
            startMs = startMs,
            startMatch = startMatch,
        )
        val windowMs = (phraseEndMs - startMs).coerceAtLeast(1L).toFloat()

        val durationMs = when (element.type) {
            ElementType.BOX, ElementType.CIRCLE, ElementType.ELLIPSE -> {
                val pathLenDp = estimatePathLengthDp(element, boardWidthDp, boardHeightDp)
                val naturalMs = (pathLenDp / BOX_PEN_SPEED_DP_PER_SEC) * 1000f
                val blended = 0.6f * naturalMs + 0.4f * windowMs
                if (blended.isFinite()) blended.roundToLong().coerceIn(BOX_MIN_DURATION_MS, BOX_MAX_DURATION_MS)
                else BOX_MIN_DURATION_MS
            }

            ElementType.ARROW,
            ElementType.LINE,
            ElementType.UNDERLINE,
            ElementType.HIGHLIGHT,
            ElementType.PATH,
            -> {
                val pathLenDp = estimatePathLengthDp(element, boardWidthDp, boardHeightDp)
                val naturalMs = (pathLenDp / ARROW_PEN_SPEED_DP_PER_SEC) * 1000f
                val blended = 0.6f * naturalMs + 0.4f * windowMs
                if (blended.isFinite()) blended.roundToLong().coerceIn(ARROW_MIN_DURATION_MS, ARROW_MAX_DURATION_MS)
                else ARROW_MIN_DURATION_MS
            }

            ElementType.TEXT -> {
                val charCount = element.text.orEmpty().length.coerceAtLeast(1)
                val naturalMs = charCount * TEXT_MS_PER_CHAR
                val blended = 0.6f * naturalMs + 0.4f * windowMs
                if (blended.isFinite()) blended.roundToLong().coerceIn(TEXT_MIN_DURATION_MS, TEXT_MAX_DURATION_MS)
                else TEXT_MIN_DURATION_MS
            }

            ElementType.IMAGE -> {
                val blended = 0.6f * IMAGE_NATURAL_DURATION_MS + 0.4f * windowMs
                if (blended.isFinite()) blended.roundToLong().coerceIn(IMAGE_MIN_DURATION_MS, IMAGE_MAX_DURATION_MS)
                else IMAGE_MIN_DURATION_MS
            }
        }

        // Shapes with text draw outline first, then reveal label AFTER outline hits ~78% (+ 60 ms pen lift)
        val labelStartOffset = (durationMs * SHAPE_LABEL_REVEAL_THRESHOLD).roundToLong() + SHAPE_PEN_LIFT_MS
        val labelDurationMs = if (!element.text.isNullOrBlank()) {
            (element.text.length * 36L).coerceIn(260L, 680L)
        } else {
            0L
        }

        return ElementTiming(
            startMs = startMs,
            phraseEndMs = phraseEndMs,
            durationMs = durationMs,
            labelStartMs = startMs + labelStartOffset,
            labelDurationMs = labelDurationMs,
            hasWordCue = hasWordCue,
        )
    }

    /**
     * Evaluates deterministic animation stage progress strictly from the master playback clock.
     * When [stepCompleted] is true (e.g. during dwellMs or on finished step), every stage is 1.0f.
     */
    fun computeStageProgress(
        element: BoardElement,
        timing: ElementTiming,
        currentPositionMs: Long,
        stepCompleted: Boolean,
    ): ElementStageProgress {
        if (stepCompleted) {
            return COMPLETED_STAGE
        }
        val elapsedMs = (currentPositionMs - timing.startMs).coerceAtLeast(0L)
        if (currentPositionMs < timing.startMs) {
            return HIDDEN_STAGE
        }

        val outlineRawT = (elapsedMs.toFloat() / timing.durationMs.toFloat()).coerceIn(0f, 1f)
        val outlineEasedT = MarkerEasing.transform(outlineRawT)

        // Subtle tinted fill fades gently only after outline passes ~60%
        val fillRawT = ((outlineRawT - 0.60f) / 0.40f).coerceIn(0f, 1f)
        val fillT = MarkerEasing.transform(fillRawT)

        val labelRawT: Float
        val labelEasedT: Float
        if (element.type == ElementType.TEXT) {
            labelRawT = outlineRawT
            labelEasedT = outlineEasedT
        } else if (timing.labelDurationMs > 0L) {
            val labelElapsed = currentPositionMs - timing.labelStartMs
            labelRawT = if (labelElapsed <= 0L) {
                0f
            } else {
                (labelElapsed.toFloat() / timing.labelDurationMs.toFloat()).coerceIn(0f, 1f)
            }
            labelEasedT = MarkerEasing.transform(labelRawT)
        } else {
            labelRawT = 1f
            labelEasedT = 1f
        }

        // Arrow shaft finishes before the last ~120 ms; arrowhead draws cleanly in the last ~120 ms
        val headDuration = minOf(ARROW_HEAD_DURATION_MS, timing.durationMs / 3L).coerceAtLeast(60L)
        val shaftDuration = (timing.durationMs - headDuration).coerceAtLeast(1L)
        val arrowShaftT = MarkerEasing.transform((elapsedMs.toFloat() / shaftDuration.toFloat()).coerceIn(0f, 1f))
        val arrowHeadT = if (elapsedMs <= shaftDuration) {
            0f
        } else {
            MarkerEasing.transform(((elapsedMs - shaftDuration).toFloat() / headDuration.toFloat()).coerceIn(0f, 1f))
        }

        return ElementStageProgress(
            outlineRawT = outlineRawT,
            outlineEasedT = outlineEasedT,
            fillT = fillT,
            labelRawT = labelRawT,
            labelEasedT = labelEasedT,
            arrowShaftT = arrowShaftT,
            arrowHeadT = arrowHeadT,
        )
    }

    /**
     * Checks whether an element is currently drawing (still animating outline, label, or arrow).
     */
    fun isAnimating(stage: ElementStageProgress, hasTextLabel: Boolean, type: ElementType): Boolean {
        return when (type) {
            ElementType.BOX, ElementType.CIRCLE, ElementType.ELLIPSE -> {
                stage.outlineRawT > 0.001f &&
                    (stage.outlineRawT < 0.999f || (hasTextLabel && stage.labelRawT < 0.999f))
            }
            ElementType.ARROW -> stage.outlineRawT > 0.001f && stage.arrowHeadT < 0.999f
            else -> stage.outlineRawT > 0.001f && stage.outlineRawT < 0.999f
        }
    }

    private fun resolvePhraseEndMs(
        element: BoardElement,
        step: LessonStep,
        safeStepDurationMs: Long,
        startMs: Long,
        startMatch: WordSpanMatch?,
    ): Long {
        element.endMs?.let { explicit ->
            if (explicit > startMs) return explicit
        }

        val anchorEnd = element.speechAnchor?.endWord?.takeIf { it.isNotBlank() }
        if (anchorEnd != null && step.words.isNotEmpty()) {
            val fromIdx = startMatch?.startIndex ?: 0
            val endMatch = findWordMatch(step.words, anchorEnd, searchFrom = fromIdx)
            if (endMatch != null && endMatch.endMs > startMs) {
                return endMatch.endMs
            }
        }

        val fracEndMs = (element.endFrac.coerceIn(0f, 1f) * safeStepDurationMs).toLong()
        if (fracEndMs > startMs) {
            return if (startMatch != null) {
                maxOf(fracEndMs, startMatch.endMs)
            } else {
                fracEndMs
            }
        }

        if (startMatch != null && startMatch.endMs > startMs) {
            return maxOf(startMatch.endMs + 450L, safeStepDurationMs.coerceAtMost(startMs + 1400L))
        }

        return safeStepDurationMs.coerceAtLeast(startMs + 600L)
    }

    fun findWordMatch(words: List<TimedWord>, query: String, searchFrom: Int = 0): WordSpanMatch? {
        val tokens = query.trim()
            .split(WHITESPACE_REGEX)
            .map { normalizeWordToken(it) }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty() || words.isEmpty()) return null

        val safeFrom = searchFrom.coerceIn(0, words.lastIndex)
        findTokenSequence(words, tokens, safeFrom, exact = true)?.let { return it }
        if (safeFrom > 0) {
            findTokenSequence(words, tokens, 0, exact = true)?.let { return it }
        }
        findTokenSequence(words, tokens, safeFrom, exact = false)?.let { return it }
        if (safeFrom > 0) {
            findTokenSequence(words, tokens, 0, exact = false)?.let { return it }
        }
        return null
    }

    private fun findTokenSequence(
        words: List<TimedWord>,
        tokens: List<String>,
        startIndex: Int,
        exact: Boolean,
    ): WordSpanMatch? {
        val lastStart = words.size - tokens.size
        if (lastStart < startIndex) return null
        for (i in startIndex..lastStart) {
            var matched = true
            for (k in tokens.indices) {
                val wordNorm = normalizeWordToken(words[i + k].w)
                val ok = if (exact) wordNorm == tokens[k] else wordNorm.contains(tokens[k])
                if (!ok) {
                    matched = false
                    break
                }
            }
            if (matched) {
                val endIdx = i + tokens.lastIndex
                return WordSpanMatch(
                    startIndex = i,
                    endIndex = endIdx,
                    startMs = words[i].startMs,
                    endMs = words[endIdx].endMs,
                )
            }
        }
        return null
    }

    private fun estimatePathLengthDp(
        element: BoardElement,
        boardWidthDp: Float,
        boardHeightDp: Float,
    ): Float {
        val bw = boardWidthDp.takeIf { it.isFinite() }?.coerceAtLeast(120f) ?: 320f
        val bh = boardHeightDp.takeIf { it.isFinite() }?.coerceAtLeast(100f) ?: 240f
        fun fin(v: Float): Float = if (v.isFinite()) v else 0f
        return when (element.type) {
            ElementType.BOX -> {
                val w = (fin(element.w) * bw).coerceAtLeast(16f)
                val h = (fin(element.h) * bh).coerceAtLeast(16f)
                2f * (w + h)
            }
            ElementType.CIRCLE -> {
                val d = min(fin(element.w) * bw, fin(element.h) * bh).coerceAtLeast(16f)
                (PI * d).toFloat()
            }
            ElementType.ELLIPSE -> {
                val a = (fin(element.w) * bw * 0.5f).coerceAtLeast(8f)
                val b = (fin(element.h) * bh * 0.5f).coerceAtLeast(8f)
                (PI * (3f * (a + b) - sqrt(((3f * a + b) * (a + 3f * b)).coerceAtLeast(1f)))).toFloat()
            }
            ElementType.ARROW, ElementType.LINE, ElementType.UNDERLINE -> {
                hypot((fin(element.x2) - fin(element.x1)) * bw, (fin(element.y2) - fin(element.y1)) * bh).coerceAtLeast(16f)
            }
            ElementType.HIGHLIGHT -> {
                if (fin(element.w) > 0f && fin(element.h) > 0f) {
                    (fin(element.w) * bw).coerceAtLeast(24f)
                } else {
                    hypot((fin(element.x2) - fin(element.x1)) * bw, (fin(element.y2) - fin(element.y1)) * bh).coerceAtLeast(24f)
                }
            }
            ElementType.PATH -> {
                if (element.points.size < 2) {
                    60f
                } else {
                    var sum = 0f
                    for (i in 1 until element.points.size) {
                        val p0 = element.points[i - 1]
                        val p1 = element.points[i]
                        sum += hypot((fin(p1.x) - fin(p0.x)) * bw, (fin(p1.y) - fin(p0.y)) * bh)
                    }
                    sum.coerceAtLeast(24f)
                }
            }
            ElementType.TEXT, ElementType.IMAGE -> 0f
        }
    }

    val HIDDEN_STAGE = ElementStageProgress(0f, 0f, 0f, 0f, 0f, 0f, 0f)
    val COMPLETED_STAGE = ElementStageProgress(1f, 1f, 1f, 1f, 1f, 1f, 1f)

    /**
     * Resolves deterministic timing windows for every block inside a Notebook step.
     * Priority per block:
     * 1) explicit startMs / endMs
     * 2) speechAnchor (startWord / endWord) matched against step.words with 150ms lead-in
     * 3) explicit startFrac / endFrac
     * 4) automatic proportional stagger if blocks omit all explicit cues.
     */
    fun resolveStepBlockTimings(
        blocks: List<NotebookBlock>,
        step: LessonStep,
        stepDurationMs: Long,
    ): Map<String, BlockTiming> {
        if (blocks.isEmpty()) return emptyMap()
        val safeDuration = stepDurationMs.coerceAtLeast(1000L)
        val hasAnyExplicitCue = blocks.any { b ->
            b.startMs != null || b.endMs != null || b.speechAnchor != null ||
                b.startFrac > 0.001f || b.endFrac < 0.999f
        }

        val weights = if (!hasAnyExplicitCue && blocks.size > 1) {
            blocks.map { estimateBlockWeight(it) }
        } else {
            emptyList()
        }
        val totalWeight = weights.sum().coerceAtLeast(1f)

        val result = LinkedHashMap<String, BlockTiming>(blocks.size)
        var cursorFrac = 0f
        blocks.forEachIndexed { idx, block ->
            val (fallbackStartFrac, fallbackEndFrac) = if (!hasAnyExplicitCue && blocks.size > 1) {
                val share = weights[idx] / totalWeight
                val s = cursorFrac
                val e = (cursorFrac + share).coerceAtMost(1f)
                cursorFrac = e
                s to maxOf(s + 0.04f, e).coerceAtMost(1f)
            } else {
                block.startFrac.coerceIn(0f, 0.999f) to
                    maxOf(block.startFrac + 0.02f, block.endFrac).coerceAtMost(1f)
            }

            val startMatch = block.speechAnchor?.startWord?.takeIf { it.isNotBlank() }?.let { query ->
                if (step.words.isNotEmpty()) findWordMatch(step.words, query, searchFrom = 0) else null
            }
            val startMs = when {
                block.startMs != null && block.startMs >= 0L -> block.startMs
                startMatch != null -> (startMatch.startMs - CUE_LEAD_IN_MS).coerceAtLeast(0L)
                else -> (fallbackStartFrac * safeDuration).toLong()
            }.coerceIn(0L, safeDuration)

            val endMatch = block.speechAnchor?.endWord?.takeIf { it.isNotBlank() }?.let { query ->
                if (step.words.isNotEmpty()) findWordMatch(step.words, query, searchFrom = startMatch?.startIndex ?: 0) else null
            }
            val rawEndMs = when {
                block.endMs != null && block.endMs > startMs -> block.endMs
                endMatch != null && endMatch.endMs > startMs -> endMatch.endMs
                else -> (fallbackEndFrac * safeDuration).toLong()
            }
            val minDuration = when (block.type) {
                BlockType.HEADING, BlockType.SUBHEADING -> 380L
                BlockType.DIAGRAM -> 480L
                BlockType.BULLET_LIST -> (block.items.size * 340L).coerceAtLeast(450L)
                BlockType.TABLE -> ((block.rows?.size ?: 0) * 520L + 420L).coerceAtLeast(600L)
                BlockType.VERSUS -> (maxOf(block.leftItems?.size ?: 0, block.rightItems?.size ?: 0) * 380L + 500L).coerceAtLeast(650L)
                BlockType.MINDMAP -> ((block.branches?.size ?: 0) * 480L + 500L).coerceAtLeast(700L)
                BlockType.BRACE -> ((block.braceItems?.size ?: 0) * 340L + 460L).coerceAtLeast(600L)
                BlockType.DOODLE -> 460L
                else -> 420L
            }
            val endMs = maxOf(rawEndMs, startMs + minDuration).coerceAtMost(safeDuration.coerceAtLeast(startMs + 250L))
            val durationMs = (endMs - startMs).coerceAtLeast(250L)

            val itemTimings = resolveListItemTimings(block, step, startMs, endMs)
            result[block.id] = BlockTiming(
                startMs = startMs,
                endMs = endMs,
                durationMs = durationMs,
                hasWordCue = startMatch != null || endMatch != null,
                itemTimings = itemTimings,
            )
        }
        return result
    }

    private fun resolveListItemTimings(
        block: NotebookBlock,
        step: LessonStep,
        blockStartMs: Long,
        blockEndMs: Long,
    ): List<ItemTiming> {
        if (block.type != BlockType.BULLET_LIST || block.items.isEmpty()) return emptyList()
        val blockDuration = (blockEndMs - blockStartMs).coerceAtLeast(300L)
        val count = block.items.size
        val weights = block.items.map { it.text.length.coerceAtLeast(10).toFloat() }
        val totalW = weights.sum().coerceAtLeast(1f)
        var cursorMs = blockStartMs
        return block.items.mapIndexed { idx, item ->
            val startMatch = item.speechAnchor?.startWord?.takeIf { it.isNotBlank() }?.let { query ->
                if (step.words.isNotEmpty()) findWordMatch(step.words, query, searchFrom = 0) else null
            }
            val shareMs = ((weights[idx] / totalW) * blockDuration).toLong().coerceAtLeast(240L)
            val sMs = when {
                item.startMs != null && item.startMs >= 0L -> item.startMs
                startMatch != null -> (startMatch.startMs - CUE_LEAD_IN_MS).coerceAtLeast(blockStartMs)
                item.startFrac != null -> blockStartMs + (item.startFrac.coerceIn(0f, 0.99f) * blockDuration).toLong()
                else -> cursorMs
            }.coerceIn(blockStartMs, blockEndMs)

            val endMatch = item.speechAnchor?.endWord?.takeIf { it.isNotBlank() }?.let { query ->
                if (step.words.isNotEmpty()) findWordMatch(step.words, query, searchFrom = startMatch?.startIndex ?: 0) else null
            }
            val eMs = when {
                item.endMs != null && item.endMs > sMs -> item.endMs
                endMatch != null && endMatch.endMs > sMs -> endMatch.endMs
                item.endFrac != null -> blockStartMs + (item.endFrac.coerceIn(0.01f, 1f) * blockDuration).toLong()
                idx == count - 1 -> blockEndMs
                else -> (sMs + shareMs).coerceAtMost(blockEndMs)
            }.coerceAtLeast(sMs + 220L)
            cursorMs = (sMs + shareMs).coerceAtMost(blockEndMs)
            ItemTiming(
                startMs = sMs,
                endMs = eMs,
                durationMs = (eMs - sMs).coerceAtLeast(220L),
            )
        }
    }

    private fun estimateBlockWeight(block: NotebookBlock): Float = when (block.type) {
        BlockType.HEADING -> (block.text.length * 1.1f).coerceIn(18f, 45f)
        BlockType.SUBHEADING -> (block.text.length * 1.0f).coerceIn(14f, 36f)
        BlockType.PARAGRAPH -> block.text.length.coerceIn(22, 120).toFloat()
        BlockType.BULLET_LIST -> block.items.sumOf { it.text.length.coerceAtLeast(12) }.coerceIn(28, 160).toFloat()
        BlockType.DEFINITION -> ((block.term.orEmpty().length + block.text.length) * 1.05f).coerceIn(24f, 110f)
        BlockType.HIGHLIGHT_NOTE -> block.text.length.coerceIn(20, 100).toFloat()
        BlockType.EXAM_POINT -> block.text.length.coerceIn(22, 110).toFloat()
        BlockType.DIAGRAM -> 38f
        BlockType.TABLE -> (36f + (block.rows?.size ?: 0) * 20f).coerceIn(36f, 160f)
        BlockType.VERSUS -> (44f + maxOf(block.leftItems?.size ?: 0, block.rightItems?.size ?: 0) * 16f).coerceIn(44f, 150f)
        BlockType.MINDMAP -> (46f + (block.branches?.size ?: 0) * 22f).coerceIn(46f, 170f)
        BlockType.BRACE -> (34f + (block.braceItems?.size ?: 0) * 14f).coerceIn(34f, 120f)
        BlockType.DOODLE -> 26f
    }

    /**
     * Smooth eased progress in [0f, 1f] for a block or bullet item window.
     */
    fun computeWindowProgress(
        startMs: Long,
        durationMs: Long,
        positionMs: Long,
        stepCompleted: Boolean,
    ): Float {
        if (stepCompleted) return 1f
        if (positionMs < startMs) return 0f
        val safeDur = durationMs.coerceAtLeast(1L).toFloat()
        val raw = ((positionMs - startMs).toFloat() / safeDur).coerceIn(0f, 1f)
        return MarkerEasing.transform(raw)
    }
}
