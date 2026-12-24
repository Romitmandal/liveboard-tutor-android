package com.romit.liveboardtutor.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romit.liveboardtutor.data.TimedWord
import com.romit.liveboardtutor.ui.theme.BoardPalette
import com.romit.liveboardtutor.ui.theme.LocalBoardPalette
import com.romit.liveboardtutor.ui.theme.UiFontFamily

/**
 * Pure helper returning `(activeWordIndex, chunkStart, chunkEnd)` for a balanced 5–7 word window.
 * Keeps phrase windows steady across multiple words and avoids 1–2 word orphan end chunks.
 */
internal fun computeKaraokeWindowBounds(
    words: List<TimedWord>,
    positionMs: Long,
    windowSize: Int,
): Triple<Int, Int, Int> {
    if (words.isEmpty()) return Triple(-1, 0, 0)
    val safeSize = windowSize.coerceIn(5, 7)
    val activeIdx = when {
        positionMs <= 0L -> -1
        else -> {
            val inRange = words.indexOfFirst { positionMs in it.startMs..it.endMs }
            if (inRange >= 0) inRange else words.indexOfLast { it.startMs <= positionMs }
        }
    }
    val rawStart = if (activeIdx >= 0) (activeIdx / safeSize) * safeSize else 0
    val remaining = words.size - rawStart
    val chunkStart = if (remaining < 3 && words.size >= safeSize) {
        (words.size - safeSize).coerceAtLeast(0)
    } else {
        rawStart
    }
    val chunkEnd = (chunkStart + safeSize).coerceAtMost(words.size)
    return Triple(activeIdx, chunkStart, chunkEnd)
}

/**
 * Subtle 5–7 word floating karaoke caption chip anchored softly above the bottom edge in Full-Screen Mode.
 * - Uses constant FontWeight and padding per word to eliminate horizontal layout jitter and TextLayoutResult thrashing.
 * - Splits window computation from chunk rendering so Compose skips the FlowRow on position ticks inside the same word.
 * - Uses `drawBehind` for the active-word soft amber pill (~22–28% alpha) with zero heavy blur or shaders.
 * - Uses `Atkinson Hyperlegible` with `includeFontPadding = true` and generous vertical padding so Hindi Devanagari matras never clip.
 */
@Composable
fun FloatingCaptionChip(
    words: List<TimedWord>,
    narration: String,
    positionMs: Long,
    compactMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBoardPalette.current
    val hasWords = words.isNotEmpty()
    if (!hasWords && narration.isBlank()) return

    val windowSize = if (compactMode) 5 else 6
    val (activeIdx, chunkStart, chunkEnd) = remember(words, positionMs, windowSize) {
        computeKaraokeWindowBounds(words, positionMs, windowSize)
    }

    val chipShape = RoundedCornerShape(14.dp)
    val chipBg = palette.canvasBackground.copy(alpha = if (palette.isDark) 0.72f else 0.78f)
    val chipBorder = palette.divider.copy(alpha = if (palette.isDark) 0.42f else 0.56f)

    val fontSize = if (compactMode) 13.5.sp else 14.5.sp
    val lineHeight = if (compactMode) 21.sp else 22.5.sp
    val baseStyle = remember(fontSize, lineHeight) {
        TextStyle(
            fontFamily = UiFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = fontSize,
            lineHeight = lineHeight,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(chipShape)
            .drawBehind {
                drawRect(color = chipBg)
            }
            .border(0.75.dp, chipBorder, chipShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        if (hasWords) {
            CaptionChunkRow(
                words = words,
                chunkStart = chunkStart,
                chunkEnd = chunkEnd,
                activeIdx = activeIdx,
                palette = palette,
                baseStyle = baseStyle,
            )
        } else {
            Text(
                text = narration,
                style = baseStyle,
                color = palette.inkMain.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 1.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaptionChunkRow(
    words: List<TimedWord>,
    chunkStart: Int,
    chunkEnd: Int,
    activeIdx: Int,
    palette: BoardPalette,
    baseStyle: TextStyle,
) {
    val activePillColor = palette.highlighter.copy(alpha = if (palette.isDark) 0.22f else 0.28f)
    val spokenColor = palette.inkMain.copy(alpha = 0.85f)
    val activeColor = palette.inkMain
    val upcomingColor = palette.inkMain.copy(alpha = 0.42f)

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        maxLines = 2,
    ) {
        for (idx in chunkStart until chunkEnd) {
            val wordText = words[idx].w
            val isActive = idx == activeIdx
            val isSpoken = activeIdx >= 0 && idx < activeIdx
            val textColor = when {
                isActive -> activeColor
                isSpoken -> spokenColor
                else -> upcomingColor
            }

            Text(
                text = wordText,
                style = baseStyle,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .drawBehind {
                        if (isActive) {
                            drawRoundRect(
                                color = activePillColor,
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            )
                        }
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}
