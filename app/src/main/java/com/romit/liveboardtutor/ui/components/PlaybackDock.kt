package com.romit.liveboardtutor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romit.liveboardtutor.data.TimedWord
import com.romit.liveboardtutor.data.TutorUiState
import com.romit.liveboardtutor.data.formatStepChipLabel
import com.romit.liveboardtutor.ui.AppIcons
import com.romit.liveboardtutor.ui.theme.LocalBoardPalette
import com.romit.liveboardtutor.ui.theme.UiFontFamily

@Composable
fun PlaybackDock(
    uiState: TutorUiState,
    compactMode: Boolean,
    onTogglePlayPause: () -> Unit,
    onPrevStep: () -> Unit,
    onNextStep: () -> Unit,
    onReplayStep: () -> Unit,
    onSeek: (Float) -> Unit,
    onSelectStep: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalBoardPalette.current
    val steps = uiState.lesson?.steps.orEmpty()
    val currentStep = uiState.currentStep
    var showFullNarration by remember { mutableStateOf(false) }
    val chipListState = rememberLazyListState()

    LaunchedEffect(uiState.currentStepIndex, steps.size) {
        if (uiState.currentStepIndex in steps.indices) {
            chipListState.animateScrollToItem(uiState.currentStepIndex)
        }
        showFullNarration = false
    }

    val elapsedMs = uiState.currentPositionMs.coerceIn(0L, uiState.durationMs.coerceAtLeast(0L))
    val speedLabel = when {
        kotlin.math.abs(uiState.playbackSpeed - 1.0f) < 0.05f -> "1x"
        kotlin.math.abs(uiState.playbackSpeed - 1.5f) < 0.05f -> "1.5x"
        kotlin.math.abs(uiState.playbackSpeed - 1.25f) < 0.05f -> "1.25x"
        else -> "0.75x"
    }

    Surface(
        color = colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(horizontal = 10.dp, vertical = if (compactMode) 4.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactMode) 2.dp else 4.dp),
        ) {
            // Horizontal scrollable step chips (with distinct Amber accent for inserted Doubt steps)
            if (steps.isNotEmpty()) {
                LazyRow(
                    state = chipListState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    itemsIndexed(steps, key = { idx, s -> "${s.id}_$idx" }) { idx, step ->
                        val isActive = idx == uiState.currentStepIndex
                        val isDone = idx < uiState.currentStepIndex
                        val isDoubt = step.isDoubt

                        val bgColor = when {
                            isDoubt && isActive -> palette.doubtActiveBg
                            isDoubt && isDone -> palette.doubtChipBg
                            isDoubt -> palette.doubtChipBg
                            isActive -> colorScheme.primary
                            isDone -> colorScheme.secondaryContainer
                            else -> colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        }
                        val textColor = when {
                            isDoubt && isActive -> palette.doubtActiveText
                            isDoubt -> colorScheme.onSurface
                            isActive -> colorScheme.onPrimary
                            isDone -> colorScheme.onSecondaryContainer
                            else -> colorScheme.onSurfaceVariant
                        }
                        val borderColor = when {
                            isDoubt -> palette.doubtChipBorder
                            isActive -> colorScheme.primary
                            else -> colorScheme.outlineVariant
                        }
                        val chipLabel = formatStepChipLabel(idx, step.label, isDoubt)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(bgColor)
                                .border(1.dp, borderColor, RoundedCornerShape(999.dp))
                                .clickable { onSelectStep(idx) }
                                .padding(
                                    horizontal = if (compactMode) 8.dp else 10.dp,
                                    vertical = if (compactMode) 3.dp else 4.dp,
                                ),
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Live Reels/Shorts-style word-by-word karaoke caption strip (falls back cleanly when words is empty)
            if (currentStep != null) {
                val hasWords = currentStep.words.isNotEmpty()
                val karaokeChunkSize = if (compactMode) 6 else 8
                val karaokeText: AnnotatedString? = if (hasWords && !showFullNarration) {
                    buildKaraokeWindow(
                        words = currentStep.words,
                        positionMs = uiState.currentPositionMs,
                        chunkSize = karaokeChunkSize,
                        activeColor = colorScheme.onSurface,
                        activeBg = palette.highlighter.copy(alpha = if (palette.isDark) 0.24f else 0.34f),
                        spokenColor = colorScheme.onSurface.copy(alpha = 0.80f),
                        upcomingColor = colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                } else {
                    null
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.surfaceVariant.copy(alpha = 0.28f))
                        .border(0.75.dp, palette.divider.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .clickable { showFullNarration = !showFullNarration }
                        .padding(horizontal = 10.dp, vertical = if (compactMode) 4.dp else 5.dp),
                ) {
                    if (karaokeText != null) {
                        Text(
                            text = karaokeText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = UiFontFamily,
                                fontSize = if (compactMode) 12.5.sp else 14.sp,
                                lineHeight = if (compactMode) 17.5.sp else 19.5.sp,
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Text(
                            text = currentStep.narration.ifBlank { uiState.audioNote ?: "No narration text" },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = UiFontFamily,
                            ),
                            color = colorScheme.onSurface,
                            maxLines = if (showFullNarration) 6 else if (compactMode) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Icon(
                        imageVector = if (showFullNarration) AppIcons.ChevronDown else AppIcons.ChevronUp,
                        contentDescription = if (showFullNarration) "Show live captions" else "Expand full narration",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }

                AnimatedVisibility(visible = showFullNarration && !uiState.audioNote.isNullOrBlank()) {
                    Text(
                        text = uiState.audioNote.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            // Scrubber + slim transport row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = formatTime(elapsedMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = uiState.stepProgress.coerceIn(0f, 1f),
                    onValueChange = onSeek,
                    enabled = uiState.totalSteps > 0,
                    colors = SliderDefaults.colors(
                        thumbColor = colorScheme.primary,
                        activeTrackColor = colorScheme.primary,
                        inactiveTrackColor = colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compactMode) 18.dp else 22.dp),
                )
                Text(
                    text = formatTime(uiState.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onReplayStep,
                    enabled = uiState.totalSteps > 0,
                    modifier = Modifier.size(if (compactMode) 30.dp else 34.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Replay,
                        contentDescription = "Replay current step",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (compactMode) 17.dp else 19.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compactMode) 4.dp else 8.dp),
                ) {
                    IconButton(
                        onClick = onPrevStep,
                        enabled = uiState.totalSteps > 0,
                        modifier = Modifier.size(if (compactMode) 32.dp else 36.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.SkipPrev,
                            contentDescription = "Previous step",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(if (compactMode) 19.dp else 21.dp),
                        )
                    }
                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        enabled = uiState.totalSteps > 0,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                        modifier = Modifier.size(if (compactMode) 34.dp else 40.dp),
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) AppIcons.Pause else AppIcons.Play,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(if (compactMode) 19.dp else 22.dp),
                        )
                    }
                    IconButton(
                        onClick = onNextStep,
                        enabled = uiState.totalSteps > 0,
                        modifier = Modifier.size(if (compactMode) 32.dp else 36.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.SkipNext,
                            contentDescription = "Next step",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(if (compactMode) 19.dp else 21.dp),
                        )
                    }
                }

                TextButton(
                    onClick = onCycleSpeed,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = colorScheme.surfaceVariant,
                        contentColor = colorScheme.onSurface,
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(if (compactMode) 26.dp else 28.dp),
                ) {
                    Text(
                        text = speedLabel,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

private fun buildKaraokeWindow(
    words: List<TimedWord>,
    positionMs: Long,
    chunkSize: Int,
    activeColor: Color,
    activeBg: Color,
    spokenColor: Color,
    upcomingColor: Color,
): AnnotatedString {
    val activeIdx = when {
        words.isEmpty() -> -1
        else -> {
            val inRange = words.indexOfFirst { positionMs in it.startMs..it.endMs }
            if (inRange >= 0) inRange else words.indexOfLast { it.startMs <= positionMs }
        }
    }
    val safeChunk = chunkSize.coerceAtLeast(4)
    val chunkStart = if (activeIdx >= 0) (activeIdx / safeChunk) * safeChunk else 0
    val chunkEnd = (chunkStart + safeChunk).coerceAtMost(words.size)

    return buildAnnotatedString {
        for (i in chunkStart until chunkEnd) {
            if (i > chunkStart) append(' ')
            val start = length
            append(words[i].w)
            val end = length
            val style = when {
                i == activeIdx -> SpanStyle(
                    color = activeColor,
                    background = activeBg,
                    fontWeight = FontWeight.Bold,
                )
                i < activeIdx -> SpanStyle(
                    color = spokenColor,
                    fontWeight = FontWeight.Normal,
                )
                else -> SpanStyle(
                    color = upcomingColor,
                    fontWeight = FontWeight.Normal,
                )
            }
            addStyle(style, start, end)
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
