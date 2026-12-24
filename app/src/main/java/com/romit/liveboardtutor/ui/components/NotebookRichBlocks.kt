package com.romit.liveboardtutor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romit.liveboardtutor.data.LessonParser
import com.romit.liveboardtutor.data.MindMapBranch
import com.romit.liveboardtutor.data.NotebookBlock
import com.romit.liveboardtutor.ui.canvas.ReusablePathDrawer
import com.romit.liveboardtutor.ui.canvas.SketchPathGenerator
import com.romit.liveboardtutor.ui.theme.BoardFontFamily
import com.romit.liveboardtutor.ui.theme.BoardPalette
import com.romit.liveboardtutor.ui.theme.UiFontFamily
import com.romit.liveboardtutor.ui.theme.harmonizeElementColor

/**
 * Normalizes a doodle icon name to one of the 12 supported pure-Kotlin vector doodles.
 * Returns null if missing or unknown so callers can gracefully skip rendering.
 */
internal fun normalizeDoodleIcon(raw: String?): String? = when (raw?.trim()?.lowercase()?.replace("-", "_")?.replace(" ", "_")) {
    "heart", "dil" -> "heart"
    "brain", "mind", "dimag" -> "brain"
    "leaf", "plant", "patta" -> "leaf"
    "water", "drop", "h2o", "pani" -> "water"
    "bulb", "idea", "tip", "light" -> "bulb"
    "warning", "alert", "caution", "trap" -> "warning"
    "check", "tick", "done", "correct" -> "check"
    "arrow_right", "arrow", "right_arrow", "next" -> "arrow_right"
    "star", "imp", "important" -> "star"
    "flask", "lab", "beaker", "enzyme", "chemistry" -> "flask"
    "bolt", "lightning", "energy", "atp", "power" -> "bolt"
    "eye", "focus", "watch", "observe" -> "eye"
    else -> null
}

/**
 * Builds a clean hand-drawn vector doodle Path scaled from a 24x24 virtual box to [sizePx].
 * Called strictly inside remember(...) so zero Path objects are created per frame.
 */
private fun buildDoodlePath(iconKey: String, sizePx: Float): Path {
    val s = sizePx / 24f
    fun x(v: Float) = v * s
    fun y(v: Float) = v * s
    return Path().apply {
        when (iconKey) {
            "heart" -> {
                moveTo(x(12f), y(20.2f))
                cubicTo(x(10.8f), y(19.1f), x(3.5f), y(13.8f), x(3.5f), y(8.6f))
                cubicTo(x(3.5f), y(5.5f), x(5.8f), y(3.6f), x(8.5f), y(3.6f))
                cubicTo(x(10.2f), y(3.6f), x(11.4f), y(4.5f), x(12f), y(5.7f))
                cubicTo(x(12.6f), y(4.5f), x(13.8f), y(3.6f), x(15.5f), y(3.6f))
                cubicTo(x(18.2f), y(3.6f), x(20.5f), y(5.5f), x(20.5f), y(8.6f))
                cubicTo(x(20.5f), y(13.8f), x(13.2f), y(19.1f), x(12f), y(20.2f))
                close()
            }

            "brain" -> {
                // Left hemisphere
                moveTo(x(11.8f), y(5.2f))
                cubicTo(x(9.5f), y(3.5f), x(6.2f), y(4.3f), x(5.8f), y(7.1f))
                cubicTo(x(3.4f), y(7.8f), x(2.9f), y(11.0f), x(4.6f), y(12.8f))
                cubicTo(x(3.5f), y(15.2f), x(5.0f), y(18.2f), x(7.7f), y(18.3f))
                cubicTo(x(8.6f), y(20.0f), x(11.4f), y(20.0f), x(11.8f), y(18.0f))
                lineTo(x(11.8f), y(5.2f))
                // Right hemisphere
                moveTo(x(12.2f), y(5.2f))
                cubicTo(x(14.5f), y(3.5f), x(17.8f), y(4.3f), x(18.2f), y(7.1f))
                cubicTo(x(20.6f), y(7.8f), x(21.1f), y(11.0f), x(19.4f), y(12.8f))
                cubicTo(x(20.5f), y(15.2f), x(19.0f), y(18.2f), x(16.3f), y(18.3f))
                cubicTo(x(15.4f), y(20.0f), x(12.6f), y(20.0f), x(12.2f), y(18.0f))
                // Subtle inner gyri folds
                moveTo(x(7.4f), y(10.0f))
                quadraticTo(x(9.2f), y(10.6f), x(9.2f), y(12.5f))
                moveTo(x(16.6f), y(10.0f))
                quadraticTo(x(14.8f), y(10.6f), x(14.8f), y(12.5f))
                moveTo(x(7.2f), y(14.7f))
                quadraticTo(x(8.8f), y(15.4f), x(10.2f), y(14.2f))
                moveTo(x(16.8f), y(14.7f))
                quadraticTo(x(15.2f), y(15.4f), x(13.8f), y(14.2f))
            }

            "leaf" -> {
                moveTo(x(4.5f), y(19.5f))
                cubicTo(x(4.2f), y(11.0f), x(10.5f), y(4.2f), x(20.0f), y(4.0f))
                cubicTo(x(19.8f), y(13.5f), x(13.0f), y(19.8f), x(4.5f), y(19.5f))
                close()
                // Midrib + veins
                moveTo(x(4.0f), y(20.2f))
                quadraticTo(x(11.2f), y(13.4f), x(17.2f), y(6.8f))
                moveTo(x(9.2f), y(15.2f))
                lineTo(x(9.0f), y(11.2f))
                moveTo(x(12.4f), y(11.9f))
                lineTo(x(16.2f), y(12.2f))
            }

            "water" -> {
                moveTo(x(12f), y(3.0f))
                cubicTo(x(12f), y(3.0f), x(5.0f), y(10.8f), x(5.0f), y(14.8f))
                cubicTo(x(5.0f), y(18.6f), x(8.1f), y(21.2f), x(12f), y(21.2f))
                cubicTo(x(15.9f), y(21.2f), x(19.0f), y(18.6f), x(19.0f), y(14.8f))
                cubicTo(x(19.0f), y(10.8f), x(12f), y(3.0f), x(12f), y(3.0f))
                close()
                // Inner glint
                moveTo(x(9.0f), y(15.0f))
                quadraticTo(x(9.2f), y(17.6f), x(11.6f), y(18.2f))
            }

            "bulb" -> {
                moveTo(x(9.2f), y(17.0f))
                cubicTo(x(6.7f), y(15.6f), x(5.5f), y(13.1f), x(5.5f), y(10.4f))
                cubicTo(x(5.5f), y(6.7f), x(8.4f), y(4.2f), x(12f), y(4.2f))
                cubicTo(x(15.6f), y(4.2f), x(18.5f), y(6.7f), x(18.5f), y(10.4f))
                cubicTo(x(18.5f), y(13.1f), x(17.3f), y(15.6f), x(14.8f), y(17.0f))
                lineTo(x(9.2f), y(17.0f))
                // Base lines
                moveTo(x(9.4f), y(19.4f))
                lineTo(x(14.6f), y(19.4f))
                moveTo(x(10.4f), y(21.5f))
                lineTo(x(13.6f), y(21.5f))
                // Filament / rays
                moveTo(x(10.2f), y(12.2f))
                quadraticTo(x(12f), y(10.0f), x(13.8f), y(12.2f))
                moveTo(x(12f), y(1.6f))
                lineTo(x(12f), y(2.7f))
                moveTo(x(3.0f), y(10.2f))
                lineTo(x(1.9f), y(10.2f))
                moveTo(x(21.0f), y(10.2f))
                lineTo(x(22.1f), y(10.2f))
            }

            "warning" -> {
                moveTo(x(12f), y(3.6f))
                lineTo(x(21.0f), y(19.6f))
                quadraticTo(x(21.2f), y(20.6f), x(20.1f), y(20.6f))
                lineTo(x(3.9f), y(20.6f))
                quadraticTo(x(2.8f), y(20.6f), x(3.0f), y(19.6f))
                close()
                // Exclamation stem
                moveTo(x(12f), y(9.2f))
                lineTo(x(12f), y(14.4f))
                // Exclamation dot
                moveTo(x(12f), y(17.0f))
                lineTo(x(12f), y(17.5f))
            }

            "check" -> {
                // Soft open circle
                moveTo(x(19.2f), y(9.2f))
                cubicTo(x(20.6f), y(13.5f), x(18.0f), y(18.5f), x(13.4f), y(19.8f))
                cubicTo(x(8.8f), y(21.0f), x(4.3f), y(18.1f), x(3.6f), y(13.5f))
                cubicTo(x(2.8f), y(8.8f), x(6.0f), y(4.4f), x(10.7f), y(3.7f))
                cubicTo(x(13.0f), y(3.4f), x(15.2f), y(4.0f), x(16.9f), y(5.2f))
                // Crisp tick
                moveTo(x(7.8f), y(12.2f))
                lineTo(x(10.9f), y(15.4f))
                lineTo(x(19.4f), y(6.4f))
            }

            "arrow_right" -> {
                moveTo(x(3.4f), y(12.2f))
                quadraticTo(x(11.6f), y(11.2f), x(19.6f), y(12.0f))
                moveTo(x(14.0f), y(6.4f))
                quadraticTo(x(16.8f), y(9.3f), x(20.2f), y(12.0f))
                quadraticTo(x(16.8f), y(14.7f), x(14.0f), y(17.6f))
            }

            "star" -> {
                moveTo(x(12.0f), y(3.0f))
                lineTo(x(14.7f), y(8.8f))
                lineTo(x(21.0f), y(9.6f))
                lineTo(x(16.4f), y(14.0f))
                lineTo(x(17.6f), y(20.4f))
                lineTo(x(12.0f), y(17.3f))
                lineTo(x(6.4f), y(20.4f))
                lineTo(x(7.6f), y(14.0f))
                lineTo(x(3.0f), y(9.6f))
                lineTo(x(9.3f), y(8.8f))
                close()
            }

            "flask" -> {
                // Neck + conical body
                moveTo(x(8.8f), y(3.6f))
                lineTo(x(15.2f), y(3.6f))
                moveTo(x(9.8f), y(3.6f))
                lineTo(x(9.8f), y(9.4f))
                lineTo(x(4.4f), y(18.8f))
                quadraticTo(x(3.9f), y(20.3f), x(5.4f), y(20.4f))
                lineTo(x(18.6f), y(20.4f))
                quadraticTo(x(20.1f), y(20.3f), x(19.6f), y(18.8f))
                lineTo(x(14.2f), y(9.4f))
                lineTo(x(14.2f), y(3.6f))
                // Liquid wave
                moveTo(x(6.7f), y(15.2f))
                quadraticTo(x(9.5f), y(14.0f), x(12f), y(15.2f))
                quadraticTo(x(14.5f), y(16.3f), x(17.3f), y(15.0f))
                // Small bubble dot
                moveTo(x(12.0f), y(11.8f))
                lineTo(x(12.2f), y(12.1f))
            }

            "bolt" -> {
                moveTo(x(13.5f), y(2.8f))
                lineTo(x(5.6f), y(13.2f))
                lineTo(x(11.6f), y(13.2f))
                lineTo(x(10.2f), y(21.2f))
                lineTo(x(18.6f), y(10.8f))
                lineTo(x(12.6f), y(10.8f))
                close()
            }

            "eye" -> {
                moveTo(x(2.4f), y(12.0f))
                quadraticTo(x(12.0f), y(4.2f), x(21.6f), y(12.0f))
                quadraticTo(x(12.0f), y(19.8f), x(2.4f), y(12.0f))
                close()
                // Iris circle
                moveTo(x(12.0f), y(8.4f))
                cubicTo(x(14.0f), y(8.4f), x(15.6f), y(10.0f), x(15.6f), y(12.0f))
                cubicTo(x(15.6f), y(14.0f), x(14.0f), y(15.6f), x(12.0f), y(15.6f))
                cubicTo(x(10.0f), y(15.6f), x(8.4f), y(14.0f), x(8.4f), y(12.0f))
                cubicTo(x(8.4f), y(10.0f), x(10.0f), y(8.4f), x(12.0f), y(8.4f))
                close()
                // Pupil
                moveTo(x(12.0f), y(11.8f))
                lineTo(x(12.1f), y(12.2f))
            }
        }
    }
}

/**
 * Hand-drawn curly brace path `{` spanning vertically from y=0 to y=[heightPx]
 * with its middle cusp pointing left at x=0 and arms anchoring at x=[widthPx].
 */
private fun buildCurlyBracePath(
    id: String,
    widthPx: Float,
    heightPx: Float,
): Path {
    val w = widthPx.coerceAtLeast(10f)
    val h = heightPx.coerceAtLeast(24f)
    val midY = h * 0.5f
    val cuspInset = w * 0.14f
    val midX = w * 0.54f
    val topBend = (h * 0.14f).coerceIn(6f, 22f)
    // Deterministic tiny bowing wobble seeded from block id
    val wobble = (((id.hashCode() and 0x7) - 3.5f) / 3.5f) * 0.9f
    return Path().apply {
        moveTo(w, 1.5f)
        cubicTo(
            midX + wobble, 0f,
            midX, topBend * 0.6f,
            midX, topBend,
        )
        lineTo(midX, midY - topBend)
        cubicTo(
            midX, midY - topBend * 0.25f,
            midX * 0.65f, midY,
            cuspInset, midY,
        )
        cubicTo(
            midX * 0.65f, midY,
            midX, midY + topBend * 0.25f,
            midX, midY + topBend,
        )
        lineTo(midX, h - topBend)
        cubicTo(
            midX, h - topBend * 0.6f,
            midX - wobble, h,
            w, h - 1.5f,
        )
    }
}

// ---------------------------------------------------------------------------
// 1. Open Notebook Table Block
// ---------------------------------------------------------------------------

@Composable
internal fun TableBlock(
    block: NotebookBlock,
    accent: Color,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val headers = block.headers.orEmpty()
    val rows = block.rows.orEmpty()
    if (headers.isEmpty() && rows.isEmpty()) return

    val colCount = maxOf(
        headers.size,
        rows.maxOfOrNull { it.size } ?: 0,
    ).coerceAtLeast(1)

    val headingText = block.heading?.takeIf { it.isNotBlank() }
    val colWeights = remember(headers, rows, colCount) {
        val raw = FloatArray(colCount) { col ->
            var maxLen = headers.getOrNull(col)?.length ?: 0
            for (r in rows) {
                val len = r.getOrNull(col)?.length ?: 0
                if (len > maxLen) maxLen = len
            }
            maxLen.coerceIn(6, 28).toFloat()
        }
        val minW = raw.minOrNull()?.coerceAtLeast(1f) ?: 1f
        val maxAllowed = minW * 2.35f
        raw.map { it.coerceAtMost(maxAllowed) }
    }

    val density = LocalDensity.current
    val pathDrawer = remember { ReusablePathDrawer() }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isNarrow = maxWidth < 300.dp
        val headingStyle = remember(accent, compactMode, isNarrow) {
            TextStyle(
                fontFamily = BoardFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compactMode || isNarrow) 14.5.sp else 16.sp,
                lineHeight = if (compactMode || isNarrow) 21.sp else 23.sp,
                color = accent,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            )
        }
        val headerStyle = remember(palette.inkMain, compactMode, isNarrow, colCount) {
            val sp = when {
                colCount >= 4 && isNarrow -> 11.sp
                compactMode || isNarrow -> 12.sp
                else -> 13.5.sp
            }
            TextStyle(
                fontFamily = BoardFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = sp,
                lineHeight = sp * 1.42f,
                color = palette.inkMain,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            )
        }
        val cellStyle = remember(palette.inkMain, compactMode, isNarrow, colCount) {
            val sp = when {
                colCount >= 4 && isNarrow -> 10.5.sp
                compactMode || isNarrow -> 11.5.sp
                else -> 13.sp
            }
            TextStyle(
                fontFamily = UiFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = sp,
                lineHeight = sp * 1.45f,
                color = palette.inkMain,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            )
        }
        val firstColStyle = remember(cellStyle) {
            cellStyle.copy(fontWeight = FontWeight.Bold)
        }

        val useHorizontalScroll = colCount >= 4 && isNarrow
        val scrollColDp = 82.dp
        val cellGap = if (isNarrow) 6.dp else 10.dp
        val tableWidthDp = if (useHorizontalScroll) {
            scrollColDp * colCount + cellGap * (colCount - 1) + 8.dp
        } else {
            maxWidth
        }
        val totalWidthPx = with(density) { tableWidthDp.toPx().coerceAtLeast(24f) }
        val jitterPx = with(density) { 1.0.dp.toPx() }
        val headerRulePath = remember(block.id, totalWidthPx, jitterPx) {
            SketchPathGenerator.buildLinePath("${block.id}_hdr_rule", totalWidthPx, 0f, jitterPx)
        }
        val rowRulePaths = remember(block.id, rows.size, totalWidthPx, jitterPx) {
            List(rows.size) { rIdx ->
                SketchPathGenerator.buildLinePath("${block.id}_row_$rIdx", totalWidthPx, 0f, jitterPx * 0.85f)
            }
        }

        // Progressive reveal windows: optional heading -> header row -> row-by-row
        val hasHeading = headingText != null
        val hasHeader = headers.isNotEmpty()
        val headingEnd = if (hasHeading) 0.16f else 0f
        val headerStart = if (hasHeading) 0.10f else 0f
        val headerEnd = when {
            hasHeader && rows.isEmpty() -> 1f
            hasHeader -> (headerStart + (1f - headerStart) * (1f / (rows.size + 1.15f)).coerceIn(0.18f, 0.34f))
            else -> headingEnd
        }
        val rowsStart = if (hasHeader) headerEnd * 0.90f else headingEnd
        val rowsSpan = (1f - rowsStart).coerceAtLeast(0.05f)
        val rowSlot = if (rows.isNotEmpty()) rowsSpan / rows.size.toFloat() else 1f
        val vPad = if (compactMode || isNarrow) 6.dp else 7.dp

        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            if (headingText != null) {
                DevanagariRevealText(
                    text = headingText,
                    style = headingStyle,
                    textMeasurer = textMeasurer,
                    progressProvider = { (progressProvider() / headingEnd.coerceAtLeast(0.01f)).coerceIn(0f, 1f) },
                    penDotColor = accent,
                    showPenDot = isActiveStep && isPlaying,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                )
            }

            val gridModifier = if (useHorizontalScroll) {
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }
            val innerTableModifier = if (useHorizontalScroll) {
                Modifier.width(tableWidthDp)
            } else {
                Modifier.fillMaxWidth()
            }

            Box(modifier = gridModifier) {
                Column(modifier = innerTableModifier) {
                    // Header row (no heavy outer grid — just bold Kalam + hand-drawn accent rule)
                    if (hasHeader) {
                        val hdrProgress: () -> Float = {
                            ((progressProvider() - headerStart) / (headerEnd - headerStart).coerceAtLeast(0.01f))
                                .coerceIn(0f, 1f)
                        }
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(cellGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val t = (hdrProgress() * 1.6f).coerceIn(0f, 1f)
                                    if (t > 0.01f) {
                                        drawRoundRect(
                                            color = accent.copy(alpha = if (palette.isDark) 0.12f else 0.08f),
                                            topLeft = Offset.Zero,
                                            size = Size(size.width * t, size.height),
                                            cornerRadius = CornerRadius(4.dp.toPx()),
                                        )
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = vPad),
                        ) {
                            for (c in 0 until colCount) {
                                val hText = headers.getOrNull(c).orEmpty()
                                val colStart = c.toFloat() / colCount.toFloat() * 0.45f
                                val colEnd = (colStart + 0.55f).coerceAtMost(1f)
                                val cellMod = if (useHorizontalScroll) {
                                    Modifier.width(scrollColDp)
                                } else {
                                    Modifier.weight(colWeights[c])
                                }
                                Box(modifier = cellMod) {
                                    if (hText.isNotEmpty()) {
                                        DevanagariRevealText(
                                            text = hText,
                                            style = headerStyle,
                                            textMeasurer = textMeasurer,
                                            progressProvider = {
                                                ((hdrProgress() - colStart) / (colEnd - colStart)).coerceIn(0f, 1f)
                                            },
                                            penDotColor = accent,
                                            showPenDot = false,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                        // Hand-drawn subtle accent separator under header
                        Canvas(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                            val t = hdrProgress()
                            val seg = pathDrawer.measureSegment(headerRulePath, t) ?: return@Canvas
                            translate(top = size.height * 0.5f) {
                                drawPath(
                                    path = seg,
                                    color = accent.copy(alpha = 0.72f),
                                    style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                        }
                    }

                    // Data rows — row-by-row reveal with warm active-row highlighter tint
                    rows.forEachIndexed { rIdx, rowCells ->
                        val rStart = rowsStart + rIdx * rowSlot
                        val rEnd = if (rIdx == rows.lastIndex) 1f else (rStart + rowSlot * 1.05f).coerceAtMost(1f)
                        val rowProgress: () -> Float = {
                            ((progressProvider() - rStart) / (rEnd - rStart).coerceAtLeast(0.01f))
                                .coerceIn(0f, 1f)
                        }
                        val rulePath = rowRulePaths[rIdx]
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(cellGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val rp = rowProgress()
                                    if (rp in 0.01f..0.985f) {
                                        // Subtle warm highlighter wash on the currently revealing row
                                        val fade = if (rp > 0.78f) (1f - rp) / 0.22f else 1f
                                        drawRect(
                                            color = palette.highlighter.copy(
                                                alpha = (if (palette.isDark) 0.14f else 0.20f) * fade,
                                            ),
                                            topLeft = Offset.Zero,
                                            size = Size(size.width * rp.coerceIn(0f, 1f), size.height),
                                        )
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = vPad),
                        ) {
                            for (c in 0 until colCount) {
                                val cellText = rowCells.getOrNull(c).orEmpty()
                                val colStart = (c.toFloat() / colCount.toFloat()) * 0.42f
                                val colEnd = (colStart + 0.58f).coerceAtMost(1f)
                                val isFirstCol = c == 0
                                val cellMod = if (useHorizontalScroll) {
                                    Modifier.width(scrollColDp)
                                } else {
                                    Modifier.weight(colWeights[c])
                                }
                                Box(modifier = cellMod) {
                                    if (cellText.isNotEmpty()) {
                                        DevanagariRevealText(
                                            text = cellText,
                                            style = if (isFirstCol) firstColStyle else cellStyle,
                                            textMeasurer = textMeasurer,
                                            progressProvider = {
                                                ((rowProgress() - colStart) / (colEnd - colStart)).coerceIn(0f, 1f)
                                            },
                                            penDotColor = accent,
                                            showPenDot = isActiveStep && isPlaying && c == colCount - 1,
                                            emphasis = block.emphasis,
                                            emphasisWashColor = palette.highlighter,
                                            emphasisUnderlineColor = accent,
                                            emphasisAlpha = if (palette.isDark) 0.22f else 0.28f,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                        // Subtle hand-drawn horizontal row divider (no vertical/outer grid)
                        Canvas(modifier = Modifier.fillMaxWidth().height(2.dp)) {
                            val t = rowProgress()
                            val seg = pathDrawer.measureSegment(rulePath, t) ?: return@Canvas
                            translate(top = size.height * 0.5f) {
                                drawPath(
                                    path = seg,
                                    color = palette.divider.copy(alpha = if (palette.isDark) 0.85f else 0.95f),
                                    style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Side-by-Side Comparison ("Versus") Block
// ---------------------------------------------------------------------------

@Composable
internal fun VersusBlock(
    block: NotebookBlock,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val leftTitle = block.leftTitle?.trim().orEmpty()
    val rightTitle = block.rightTitle?.trim().orEmpty()
    val leftItems = block.leftItems.orEmpty()
    val rightItems = block.rightItems.orEmpty()
    if (leftTitle.isEmpty() && rightTitle.isEmpty() && leftItems.isEmpty() && rightItems.isEmpty()) return

    val centerLabel = block.centerLabel?.takeIf { it.isNotBlank() } ?: "VS"
    val leftAccent = remember(block.leftColor, palette) {
        if (!block.leftColor.isNullOrBlank()) {
            harmonizeElementColor(LessonParser.parseColor(block.leftColor, palette.accentBlue), palette)
        } else palette.accentBlue
    }
    val rightAccent = remember(block.rightColor, palette) {
        if (!block.rightColor.isNullOrBlank()) {
            harmonizeElementColor(LessonParser.parseColor(block.rightColor, palette.warningTerracotta), palette)
        } else palette.warningTerracotta
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        val stackVertically = maxWidth < 300.dp

        if (stackVertically) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                VersusColumnCard(
                    id = "${block.id}_L",
                    title = leftTitle,
                    items = leftItems,
                    accent = leftAccent,
                    palette = palette,
                    compactMode = compactMode,
                    textMeasurer = textMeasurer,
                    isActiveStep = isActiveStep,
                    isPlaying = isPlaying,
                    emphasis = block.emphasis,
                    progressProvider = { (progressProvider() / 0.50f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                VersusBadgeRow(
                    label = centerLabel,
                    palette = palette,
                    progressProvider = { ((progressProvider() - 0.36f) / 0.22f).coerceIn(0f, 1f) },
                )
                VersusColumnCard(
                    id = "${block.id}_R",
                    title = rightTitle,
                    items = rightItems,
                    accent = rightAccent,
                    palette = palette,
                    compactMode = compactMode,
                    textMeasurer = textMeasurer,
                    isActiveStep = isActiveStep,
                    isPlaying = isPlaying,
                    emphasis = block.emphasis,
                    progressProvider = { ((progressProvider() - 0.45f) / 0.55f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                VersusColumnCard(
                    id = "${block.id}_L",
                    title = leftTitle,
                    items = leftItems,
                    accent = leftAccent,
                    palette = palette,
                    compactMode = compactMode,
                    textMeasurer = textMeasurer,
                    isActiveStep = isActiveStep,
                    isPlaying = isPlaying,
                    emphasis = block.emphasis,
                    progressProvider = { (progressProvider() / 0.65f).coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f),
                )
                VersusBadgeCenter(
                    label = centerLabel,
                    palette = palette,
                    progressProvider = { ((progressProvider() - 0.14f) / 0.22f).coerceIn(0f, 1f) },
                    modifier = Modifier.padding(top = 8.dp),
                )
                VersusColumnCard(
                    id = "${block.id}_R",
                    title = rightTitle,
                    items = rightItems,
                    accent = rightAccent,
                    palette = palette,
                    compactMode = compactMode,
                    textMeasurer = textMeasurer,
                    isActiveStep = isActiveStep,
                    isPlaying = isPlaying,
                    emphasis = block.emphasis,
                    progressProvider = { ((progressProvider() - 0.30f) / 0.70f).coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun VersusColumnCard(
    id: String,
    title: String,
    items: List<String>,
    accent: Color,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    emphasis: List<String>?,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val titleStyle = remember(accent, compactMode) {
        TextStyle(
            fontFamily = BoardFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compactMode) 14.sp else 15.5.sp,
            lineHeight = if (compactMode) 20.sp else 22.sp,
            color = accent,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    val itemStyle = remember(palette.inkMain, compactMode) {
        TextStyle(
            fontFamily = UiFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (compactMode) 12.sp else 13.sp,
            lineHeight = if (compactMode) 18.sp else 19.5.sp,
            color = palette.inkMain,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    val density = LocalDensity.current
    val pathDrawer = remember { ReusablePathDrawer() }

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                alpha = (progressProvider() * 3.5f).coerceIn(0f, 1f)
            }
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = if (palette.isDark) 0.08f else 0.06f))
            .drawBehind {
                // Subtle accent top bar drawn progressively
                val barT = (progressProvider() * 2.4f).coerceIn(0f, 1f)
                if (barT > 0.01f) {
                    drawRect(
                        color = accent.copy(alpha = 0.78f),
                        topLeft = Offset.Zero,
                        size = Size(size.width * barT, 3.dp.toPx()),
                    )
                }
            }
            .padding(horizontal = 9.dp, vertical = 8.dp),
    ) {
        val barWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(16f) }
        val jitterPx = with(density) { 0.8.dp.toPx() }
        val underlinePath = remember(id, barWidthPx, jitterPx) {
            SketchPathGenerator.buildLinePath("${id}_ul", barWidthPx, 0f, jitterPx)
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(if (compactMode) 4.dp else 5.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (title.isNotEmpty()) {
                DevanagariRevealText(
                    text = title,
                    style = titleStyle,
                    textMeasurer = textMeasurer,
                    progressProvider = { (progressProvider() / 0.34f).coerceIn(0f, 1f) },
                    penDotColor = accent,
                    showPenDot = isActiveStep && isPlaying,
                    modifier = Modifier.fillMaxWidth(),
                )
                Canvas(modifier = Modifier.fillMaxWidth().height(2.dp)) {
                    val t = (progressProvider() / 0.36f).coerceIn(0f, 1f)
                    val seg = pathDrawer.measureSegment(underlinePath, t) ?: return@Canvas
                    translate(top = size.height * 0.5f) {
                        drawPath(
                            path = seg,
                            color = accent.copy(alpha = 0.42f),
                            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
            }

            val itemsStart = if (title.isNotEmpty()) 0.28f else 0f
            val slot = if (items.isNotEmpty()) (1f - itemsStart) / items.size.toFloat() else 1f
            items.forEachIndexed { idx, line ->
                val iStart = itemsStart + idx * slot
                val iEnd = if (idx == items.lastIndex) 1f else (iStart + slot * 1.08f).coerceAtMost(1f)
                val itemProg: () -> Float = {
                    ((progressProvider() - iStart) / (iEnd - iStart).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                }
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Canvas(modifier = Modifier.padding(top = 6.5.dp).size(5.dp)) {
                        val t = (itemProg() * 4f).coerceIn(0f, 1f)
                        if (t <= 0.01f) return@Canvas
                        drawCircle(
                            color = accent.copy(alpha = 0.85f * t),
                            radius = size.minDimension * 0.48f * t,
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                        )
                    }
                    DevanagariRevealText(
                        text = line,
                        style = itemStyle,
                        textMeasurer = textMeasurer,
                        progressProvider = itemProg,
                        penDotColor = accent,
                        showPenDot = isActiveStep && isPlaying,
                        emphasis = emphasis,
                        emphasisWashColor = palette.highlighter,
                        emphasisUnderlineColor = accent,
                        emphasisAlpha = if (palette.isDark) 0.22f else 0.28f,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun VersusBadgeCenter(
    label: String,
    palette: BoardPalette,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val style = remember(palette.warningTerracotta) {
        TextStyle(
            fontFamily = BoardFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = palette.warningTerracotta,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                val t = progressProvider()
                alpha = t
                val s = 0.72f + 0.28f * t
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(999.dp))
            .background(palette.surfaceElevated)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        androidx.compose.material3.Text(
            text = label,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 72.dp),
        )
    }
}

@Composable
private fun VersusBadgeRow(
    label: String,
    palette: BoardPalette,
    progressProvider: () -> Float,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = progressProvider() },
    ) {
        Box(modifier = Modifier.weight(1f).height(1.dp).background(palette.divider))
        VersusBadgeCenter(label = label, palette = palette, progressProvider = progressProvider)
        Box(modifier = Modifier.weight(1f).height(1.dp).background(palette.divider))
    }
}

// ---------------------------------------------------------------------------
// 3. Hierarchical Mind Map Tree Block (Dynamic Non-Overlapping Layout)
// ---------------------------------------------------------------------------

private data class MindMapChildNode(
    val layout: TextLayoutResult,
    val pos: Offset,
    val connectorPath: Path,
    val startFrac: Float,
    val endFrac: Float,
)

private data class MindMapBranchNode(
    val labelLayout: TextLayoutResult,
    val pillRect: Rect,
    val labelPos: Offset,
    val accent: Color,
    val connectorPath: Path,
    val children: List<MindMapChildNode>,
    val startFrac: Float,
    val endFrac: Float,
)

private data class MindMapGeometry(
    val totalHeightPx: Float,
    val rootLayout: TextLayoutResult,
    val rootRect: Rect,
    val rootLabelPos: Offset,
    val rootBoxPath: Path,
    val branchNodes: List<MindMapBranchNode>,
)

@Composable
internal fun MindMapBlock(
    block: NotebookBlock,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val rootText = block.root?.trim().orEmpty()
    val branches = block.branches.orEmpty()
    if (rootText.isEmpty() && branches.isEmpty()) return

    val fallbackAccents = remember(palette) {
        listOf(
            palette.accentBlue,
            palette.successGreen,
            palette.warningTerracotta,
            palette.warnStatus,
        )
    }
    val density = LocalDensity.current
    val pathDrawer = remember { ReusablePathDrawer() }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        val maxWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(80f) }
        val isNarrow = maxWidth < 300.dp

        val rootStyle = remember(palette.inkMain, compactMode, isNarrow) {
            TextStyle(
                fontFamily = BoardFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compactMode || isNarrow) 14.5.sp else 16.sp,
                lineHeight = if (compactMode || isNarrow) 21.sp else 23.sp,
                color = palette.inkMain,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            )
        }
        val branchStyle = remember(palette.inkMain, compactMode, isNarrow) {
            TextStyle(
                fontFamily = BoardFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compactMode || isNarrow) 13.sp else 14.sp,
                lineHeight = if (compactMode || isNarrow) 19.sp else 20.5.sp,
                color = palette.inkMain,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            )
        }
        val childStyle = remember(palette.inkSecondary, compactMode, isNarrow) {
            TextStyle(
                fontFamily = UiFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = if (compactMode || isNarrow) 11.5.sp else 12.5.sp,
                lineHeight = if (compactMode || isNarrow) 17.sp else 18.5.sp,
                color = palette.inkSecondary,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            )
        }

        // Precompute EVERY TextLayoutResult, bounding Rect, and curved Bézier Path ONCE!
        val geom = remember(
            block.id,
            rootText,
            branches,
            maxWidthPx,
            palette,
            compactMode,
            isNarrow,
            density,
            textMeasurer,
        ) {
            val padH = with(density) { 10.dp.toPx() }
            val padV = with(density) { 6.dp.toPx() }
            val rootPadH = with(density) { 12.dp.toPx() }
            val rootPadV = with(density) { 7.dp.toPx() }
            val trunkX = with(density) { (if (isNarrow) 8.dp else 14.dp).toPx() }
            val branchStartX = with(density) { (if (isNarrow) 22.dp else 36.dp).toPx() }
            val childStartX = with(density) { (if (isNarrow) 38.dp else 60.dp).toPx() }
            val branchGap = with(density) { 10.dp.toPx() }
            val childGap = with(density) { 5.dp.toPx() }
            val rootToBranchGap = with(density) { 12.dp.toPx() }
            val jitterPx = with(density) { 1.1.dp.toPx() }

            val rootLabel = rootText.ifEmpty { "Overview" }
            val rootMaxW = (maxWidthPx - rootPadH * 2f - 4f).toInt().coerceAtLeast(40)
            val rootLayout = textMeasurer.measure(
                text = rootLabel,
                style = rootStyle,
                constraints = Constraints(maxWidth = rootMaxW),
            )
            val rootW = (rootLayout.size.width + rootPadH * 2f).coerceAtMost(maxWidthPx - 2f)
            val rootH = rootLayout.size.height + rootPadV * 2f
            val rootRect = Rect(left = 1f, top = 2f, right = 1f + rootW, bottom = 2f + rootH)
            val rootLabelPos = Offset(rootRect.left + rootPadH, rootRect.top + rootPadV)
            val rootBoxPath = SketchPathGenerator.buildBoxPath(
                elementId = "${block.id}_mm_root",
                widthPx = rootRect.width,
                heightPx = rootRect.height,
                cornerRadiusPx = with(density) { 10.dp.toPx() },
                jitterPx = jitterPx,
            )

            val branchNodes = ArrayList<MindMapBranchNode>(branches.size)
            var cursorY = rootRect.bottom + if (branches.isNotEmpty()) rootToBranchGap else 2f

            val rootAnchorEnd = if (branches.isEmpty()) 1f else 0.20f
            val branchesTotalSpan = (1f - rootAnchorEnd).coerceAtLeast(0.05f)
            val totalSlots = branches.sumOf { 1 + it.children.size }.coerceAtLeast(1)
            var slotCursor = 0

            branches.forEachIndexed { bIdx, branch ->
                val bAccent = if (!branch.colorHex.isNullOrBlank()) {
                    harmonizeElementColor(
                        LessonParser.parseColor(branch.colorHex, fallbackAccents[bIdx % fallbackAccents.size]),
                        palette,
                    )
                } else {
                    fallbackAccents[bIdx % fallbackAccents.size]
                }
                val bMaxW = (maxWidthPx - branchStartX - padH * 2f - 4f).toInt().coerceAtLeast(40)
                val bLayout = textMeasurer.measure(
                    text = branch.label,
                    style = branchStyle.copy(color = bAccent),
                    constraints = Constraints(maxWidth = bMaxW),
                )
                val pillW = (bLayout.size.width + padH * 2f).coerceAtMost(maxWidthPx - branchStartX - 2f)
                val pillH = bLayout.size.height + padV * 2f
                val pillRect = Rect(
                    left = branchStartX,
                    top = cursorY,
                    right = branchStartX + pillW,
                    bottom = cursorY + pillH,
                )
                val labelPos = Offset(pillRect.left + padH, pillRect.top + padV)
                val midY = pillRect.center.y

                // Smooth curved quadratic Bézier branch arm from root bottom trunk -> branch pill
                val startY = if (bIdx == 0) rootRect.bottom else branchNodes.last().pillRect.center.y
                val branchCurve = Path().apply {
                    moveTo(trunkX, startY)
                    lineTo(trunkX, (midY - (midY - startY).coerceAtMost(18f)).coerceAtLeast(startY))
                    quadraticTo(trunkX, midY, branchStartX, midY)
                }

                val bStartFrac = rootAnchorEnd + (slotCursor.toFloat() / totalSlots.toFloat()) * branchesTotalSpan
                slotCursor += 1
                val bEndFrac = rootAnchorEnd + (slotCursor.toFloat() / totalSlots.toFloat()) * branchesTotalSpan

                var childCursorY = pillRect.bottom + if (branch.children.isNotEmpty()) childGap + 2f else 0f
                val subTrunkX = branchStartX + with(density) { 10.dp.toPx() }
                val childNodes = ArrayList<MindMapChildNode>(branch.children.size)

                branch.children.forEachIndexed { cIdx, childText ->
                    val cMaxW = (maxWidthPx - childStartX - 6f).toInt().coerceAtLeast(36)
                    val cLayout = textMeasurer.measure(
                        text = childText,
                        style = childStyle,
                        constraints = Constraints(maxWidth = cMaxW),
                    )
                    val cPos = Offset(childStartX, childCursorY)
                    val cMidY = childCursorY + cLayout.size.height * 0.5f
                    val cAnchorY = if (cIdx == 0) pillRect.bottom else childNodes.last().let { prev ->
                        prev.pos.y + prev.layout.size.height * 0.5f
                    }
                    val childCurve = Path().apply {
                        moveTo(subTrunkX, cAnchorY)
                        lineTo(subTrunkX, (cMidY - 10f).coerceAtLeast(cAnchorY))
                        quadraticTo(subTrunkX, cMidY, childStartX - with(density) { 5.dp.toPx() }, cMidY)
                    }
                    val cStartFrac = rootAnchorEnd + (slotCursor.toFloat() / totalSlots.toFloat()) * branchesTotalSpan
                    slotCursor += 1
                    val cEndFrac = (rootAnchorEnd + (slotCursor.toFloat() / totalSlots.toFloat()) * branchesTotalSpan)
                        .coerceAtMost(1f)
                    childNodes.add(
                        MindMapChildNode(
                            layout = cLayout,
                            pos = cPos,
                            connectorPath = childCurve,
                            startFrac = cStartFrac,
                            endFrac = cEndFrac,
                        )
                    )
                    childCursorY += cLayout.size.height + childGap
                }

                branchNodes.add(
                    MindMapBranchNode(
                        labelLayout = bLayout,
                        pillRect = pillRect,
                        labelPos = labelPos,
                        accent = bAccent,
                        connectorPath = branchCurve,
                        children = childNodes,
                        startFrac = bStartFrac,
                        endFrac = bEndFrac,
                    )
                )
                cursorY = (if (childNodes.isNotEmpty()) childCursorY - childGap else pillRect.bottom) + branchGap
            }

            MindMapGeometry(
                totalHeightPx = (cursorY - (if (branches.isNotEmpty()) branchGap else 0f) + with(density) { 6.dp.toPx() })
                    .coerceAtLeast(rootH + 8f),
                rootLayout = rootLayout,
                rootRect = rootRect,
                rootLabelPos = rootLabelPos,
                rootBoxPath = rootBoxPath,
                branchNodes = branchNodes,
            )
        }

        val totalHeightDp = with(density) { geom.totalHeightPx.toDp() }
        val rootAccent = palette.accentBlue
        val topBleed = with(density) { 8.dp.toPx() }
        val botBleed = with(density) { 10.dp.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeightDp),
        ) {
            val overall = progressProvider().coerceIn(0f, 1f)
            if (overall <= 0.005f) return@Canvas

            val rootSpan = if (geom.branchNodes.isEmpty()) 1f else 0.22f
            val rootP = (overall / rootSpan).coerceIn(0f, 1f)

            // 1) Root node card + hand-drawn border + Devanagari-safe text
            val fillT = ((rootP - 0.35f) / 0.65f).coerceIn(0f, 1f)
            if (fillT > 0.01f) {
                drawRoundRect(
                    color = rootAccent.copy(alpha = (if (palette.isDark) 0.16f else 0.10f) * fillT),
                    topLeft = geom.rootRect.topLeft,
                    size = geom.rootRect.size,
                    cornerRadius = CornerRadius(10.dp.toPx()),
                )
            }
            pathDrawer.measureSegment(geom.rootBoxPath, rootP)?.let { seg ->
                translate(left = geom.rootRect.left, top = geom.rootRect.top) {
                    drawPath(
                        path = seg,
                        color = rootAccent.copy(alpha = 0.88f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            val rootTextP = ((rootP - 0.18f) / 0.82f).coerceIn(0f, 1f)
            if (rootTextP > 0.01f) {
                translate(left = geom.rootLabelPos.x, top = geom.rootLabelPos.y) {
                    drawRevealTextLayout(
                        layout = geom.rootLayout,
                        progress = rootTextP,
                        topBleedPx = topBleed,
                        bottomBleedPx = botBleed,
                        penDotColor = rootAccent,
                        showPenDot = isActiveStep && isPlaying,
                        clipWidthPx = geom.rootLayout.size.width.toFloat(),
                    )
                }
            }

            // 2) Branches & children with progressive PathMeasure Bézier curves
            for (node in geom.branchNodes) {
                val bSpan = (node.endFrac - node.startFrac).coerceAtLeast(0.04f)
                val bp = ((overall - node.startFrac) / bSpan).coerceIn(0f, 1f)
                if (bp <= 0.005f) continue

                val curveT = (bp / 0.55f).coerceIn(0f, 1f)
                pathDrawer.measureSegment(node.connectorPath, curveT)?.let { seg ->
                    drawPath(
                        path = seg,
                        color = node.accent.copy(alpha = 0.72f),
                        style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                val nodeT = ((bp - 0.25f) / 0.75f).coerceIn(0f, 1f)
                if (nodeT > 0.01f) {
                    drawRoundRect(
                        color = node.accent.copy(alpha = (if (palette.isDark) 0.16f else 0.10f) * nodeT),
                        topLeft = node.pillRect.topLeft,
                        size = node.pillRect.size,
                        cornerRadius = CornerRadius(7.dp.toPx()),
                    )
                    drawRoundRect(
                        color = node.accent.copy(alpha = 0.55f * nodeT),
                        topLeft = node.pillRect.topLeft,
                        size = node.pillRect.size,
                        cornerRadius = CornerRadius(7.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                    translate(left = node.labelPos.x, top = node.labelPos.y) {
                        drawRevealTextLayout(
                            layout = node.labelLayout,
                            progress = nodeT,
                            topBleedPx = topBleed,
                            bottomBleedPx = botBleed,
                            penDotColor = node.accent,
                            showPenDot = isActiveStep && isPlaying,
                            clipWidthPx = node.labelLayout.size.width.toFloat(),
                        )
                    }
                }

                for (child in node.children) {
                    val cSpan = (child.endFrac - child.startFrac).coerceAtLeast(0.03f)
                    val cp = ((overall - child.startFrac) / cSpan).coerceIn(0f, 1f)
                    if (cp <= 0.005f) continue

                    val cCurveT = (cp / 0.50f).coerceIn(0f, 1f)
                    pathDrawer.measureSegment(child.connectorPath, cCurveT)?.let { seg ->
                        drawPath(
                            path = seg,
                            color = node.accent.copy(alpha = 0.45f),
                            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                    val cTextT = ((cp - 0.20f) / 0.80f).coerceIn(0f, 1f)
                    if (cTextT > 0.01f) {
                        translate(left = child.pos.x, top = child.pos.y) {
                            drawRevealTextLayout(
                                layout = child.layout,
                                progress = cTextT,
                                topBleedPx = topBleed,
                                bottomBleedPx = botBleed,
                                penDotColor = node.accent,
                                showPenDot = isActiveStep && isPlaying,
                                clipWidthPx = child.layout.size.width.toFloat(),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Curly-Brace Classification Group Block
// ---------------------------------------------------------------------------

@Composable
internal fun BraceBlock(
    block: NotebookBlock,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val title = block.braceTitle?.trim().orEmpty()
    val items = block.braceItems.orEmpty()
    if (title.isEmpty() && items.isEmpty()) return

    val accent = remember(block.braceColor, block.colorHex, palette) {
        val hex = block.braceColor ?: block.colorHex
        if (!hex.isNullOrBlank()) {
            harmonizeElementColor(LessonParser.parseColor(hex, palette.successGreen), palette)
        } else palette.successGreen
    }
    val density = LocalDensity.current
    val pathDrawer = remember { ReusablePathDrawer() }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        val isNarrow = maxWidth < 300.dp
        val maxWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(80f) }

        val titleStyle = remember(accent, compactMode, isNarrow) {
            TextStyle(
                fontFamily = BoardFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compactMode || isNarrow) 14.sp else 15.5.sp,
                lineHeight = if (compactMode || isNarrow) 20.sp else 22.sp,
                color = accent,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            )
        }
        val itemStyle = remember(palette.inkMain, compactMode, isNarrow) {
            TextStyle(
                fontFamily = UiFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = if (compactMode || isNarrow) 12.5.sp else 13.5.sp,
                lineHeight = if (compactMode || isNarrow) 18.5.sp else 20.5.sp,
                color = palette.inkMain,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            )
        }

        val braceW = with(density) { (if (isNarrow) 14.dp else 18.dp).toPx() }
        val gap = with(density) { (if (isNarrow) 6.dp else 9.dp).toPx() }
        val bulletOffsetPx = with(density) { 7.dp.toPx() }
        val titleMaxW = (maxWidthPx * (if (isNarrow) 0.34f else 0.32f)).coerceIn(
            with(density) { 64.dp.toPx() },
            with(density) { 128.dp.toPx() },
        ).coerceAtMost((maxWidthPx * 0.42f).coerceAtLeast(48f))
        val itemsLeftX = titleMaxW + gap + braceW + gap
        val itemsMaxW = (maxWidthPx - itemsLeftX - bulletOffsetPx - 4f).coerceAtLeast(24f)
        val itemGapPx = with(density) { (if (compactMode || isNarrow) 6.dp else 8.dp).toPx() }
        val vPadPx = with(density) { 5.dp.toPx() }

        val braceGeom = remember(block.id, title, items, maxWidthPx, titleStyle, itemStyle, density, textMeasurer) {
            val titleLayout = if (title.isNotEmpty()) {
                textMeasurer.measure(
                    text = title,
                    style = titleStyle,
                    constraints = Constraints(maxWidth = titleMaxW.toInt().coerceAtLeast(32)),
                )
            } else null

            val itemLayouts = items.map { itemText ->
                textMeasurer.measure(
                    text = itemText,
                    style = itemStyle,
                    constraints = Constraints(maxWidth = itemsMaxW.toInt().coerceAtLeast(32)),
                )
            }
            val stackedH = if (itemLayouts.isNotEmpty()) {
                itemLayouts.sumOf { it.size.height } + itemGapPx * (itemLayouts.size - 1)
            } else 0f

            val titleH = titleLayout?.size?.height?.toFloat() ?: 0f
            val totalH = maxOf(stackedH, titleH, with(density) { 36.dp.toPx() }) + vPadPx * 2f
            val bracePath = buildCurlyBracePath(block.id, braceW, totalH - vPadPx * 0.8f)

            Triple(titleLayout, itemLayouts, Pair(totalH, bracePath))
        }

        val titleLayout = braceGeom.first
        val itemLayouts = braceGeom.second
        val totalHeightPx = braceGeom.third.first
        val bracePath = braceGeom.third.second
        val totalHeightDp = with(density) { totalHeightPx.toDp() }
        val topBleed = with(density) { 8.dp.toPx() }
        val botBleed = with(density) { 10.dp.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeightDp),
        ) {
            val p = progressProvider().coerceIn(0f, 1f)
            if (p <= 0.005f) return@Canvas

            // 1) Left brace title centered vertically
            val titleP = (p / 0.30f).coerceIn(0f, 1f)
            if (titleLayout != null && titleP > 0.01f) {
                val tx = (titleMaxW - titleLayout.size.width).coerceAtLeast(0f)
                val ty = (totalHeightPx - titleLayout.size.height) * 0.5f
                translate(left = tx, top = ty) {
                    drawRevealTextLayout(
                        layout = titleLayout,
                        progress = titleP,
                        topBleedPx = topBleed,
                        bottomBleedPx = botBleed,
                        penDotColor = accent,
                        showPenDot = isActiveStep && isPlaying,
                        clipWidthPx = titleLayout.size.width.toFloat(),
                    )
                }
            }

            // 2) Curly brace `{` traced top-to-bottom via PathMeasure.getSegment
            val braceP = ((p - 0.14f) / 0.36f).coerceIn(0f, 1f)
            pathDrawer.measureSegment(bracePath, braceP)?.let { seg ->
                translate(left = titleMaxW + gap, top = vPadPx * 0.4f) {
                    drawPath(
                        path = seg,
                        color = accent.copy(alpha = 0.85f),
                        style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }

            // 3) Stacked items on right
            if (itemLayouts.isNotEmpty()) {
                val itemsStart = 0.30f
                val slot = (1f - itemsStart) / itemLayouts.size.toFloat()
                val stackedH = itemLayouts.sumOf { it.size.height } + itemGapPx * (itemLayouts.size - 1)
                var iy = (totalHeightPx - stackedH) * 0.5f
                itemLayouts.forEachIndexed { idx, layout ->
                    val iStart = itemsStart + idx * slot
                    val iEnd = if (idx == itemLayouts.lastIndex) 1f else (iStart + slot * 1.08f).coerceAtMost(1f)
                    val ip = ((p - iStart) / (iEnd - iStart).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                    if (ip > 0.01f) {
                        // Tiny accent tick dot beside each item
                        val dotScale = (ip * 4f).coerceIn(0f, 1f)
                        drawCircle(
                            color = accent.copy(alpha = 0.78f * dotScale),
                            radius = 2.3.dp.toPx() * dotScale,
                            center = Offset(itemsLeftX + 1.dp.toPx(), iy + layout.size.height * 0.48f),
                        )
                        translate(left = itemsLeftX + bulletOffsetPx, top = iy) {
                            drawRevealTextLayout(
                                layout = layout,
                                progress = ip,
                                topBleedPx = topBleed,
                                bottomBleedPx = botBleed,
                                penDotColor = accent,
                                showPenDot = isActiveStep && isPlaying,
                                clipWidthPx = layout.size.width.toFloat(),
                            )
                        }
                    }
                    iy += layout.size.height + itemGapPx
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Lightweight Stroke-Animated Hand-Drawn Doodle Icon Block
// ---------------------------------------------------------------------------

@Composable
internal fun DoodleBlock(
    block: NotebookBlock,
    accent: Color,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val iconKey = normalizeDoodleIcon(block.icon) ?: return
    val iconSizeDp = if (compactMode) 28.dp else 32.dp
    val density = LocalDensity.current
    val iconSizePx = with(density) { iconSizeDp.toPx() }
    val doodlePath = remember(iconKey, iconSizePx) { buildDoodlePath(iconKey, iconSizePx) }
    val pathDrawer = remember { ReusablePathDrawer() }
    val caption = block.caption?.takeIf { it.isNotBlank() } ?: block.text.takeIf { it.isNotBlank() }

    val captionStyle = remember(accent, palette.inkSecondary, compactMode) {
        TextStyle(
            fontFamily = BoardFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compactMode) 13.sp else 14.sp,
            lineHeight = if (compactMode) 18.5.sp else 20.sp,
            color = accent,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Canvas(
            modifier = Modifier
                .size(iconSizeDp)
                .drawBehind {
                    val t = (progressProvider() * 2.2f).coerceIn(0f, 1f)
                    if (t > 0.01f) {
                        drawCircle(
                            color = accent.copy(alpha = (if (palette.isDark) 0.14f else 0.09f) * t),
                            radius = size.minDimension * 0.52f * t,
                        )
                    }
                },
        ) {
            val iconT = (progressProvider() / (if (caption != null) 0.62f else 1f)).coerceIn(0f, 1f)
            val seg = pathDrawer.measureSegment(doodlePath, iconT) ?: return@Canvas
            drawPath(
                path = seg,
                color = accent.copy(alpha = 0.90f),
                style = Stroke(
                    width = 2.0.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
        if (caption != null) {
            DevanagariRevealText(
                text = caption,
                style = captionStyle,
                textMeasurer = textMeasurer,
                progressProvider = { ((progressProvider() - 0.30f) / 0.70f).coerceIn(0f, 1f) },
                penDotColor = accent,
                showPenDot = isActiveStep && isPlaying,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
