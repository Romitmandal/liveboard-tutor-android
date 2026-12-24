package com.romit.liveboardtutor.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.romit.liveboardtutor.data.TutorUiState
import com.romit.liveboardtutor.ui.AppIcons

@Composable
fun PlaybackDock(
    uiState: TutorUiState,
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
    val step = uiState.currentStep
    var captionExpanded by remember { mutableStateOf(false) }

    val elapsedMs = (uiState.stepProgress * uiState.durationMs).toLong()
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
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Narration & Step badge row
            if (step != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { captionExpanded = !captionExpanded }
                        .padding(vertical = 2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colorScheme.primaryContainer)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${uiState.currentStepIndex + 1}/${uiState.totalSteps} · ${step.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = step.narration.ifBlank { uiState.audioNote ?: "No narration text" },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurface,
                        maxLines = if (captionExpanded) 6 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (!uiState.audioNote.isNullOrBlank()) {
                    Text(
                        text = uiState.audioNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Compact scrubber + time
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        .height(24.dp),
                )
                Text(
                    text = formatTime(uiState.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            // Slim transport controls row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Step indicator dots (tappable)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 2.dp),
                ) {
                    val maxDots = uiState.totalSteps.coerceAtMost(8)
                    for (idx in 0 until maxDots) {
                        val active = idx == uiState.currentStepIndex
                        Box(
                            modifier = Modifier
                                .size(width = if (active) 16.dp else 7.dp, height = 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) colorScheme.primary
                                    else if (idx < uiState.currentStepIndex) colorScheme.secondary
                                    else colorScheme.outlineVariant
                                )
                                .clickable { onSelectStep(idx) }
                        )
                    }
                    if (uiState.totalSteps > 8) {
                        Text(
                            text = "+${uiState.totalSteps - 8}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Core Playback Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onReplayStep,
                        enabled = uiState.totalSteps > 0,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Replay,
                            contentDescription = "Replay step",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onPrevStep,
                        enabled = uiState.totalSteps > 0,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.SkipPrev,
                            contentDescription = "Previous step",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        enabled = uiState.totalSteps > 0,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) AppIcons.Pause else AppIcons.Play,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = onNextStep,
                        enabled = uiState.totalSteps > 0,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.SkipNext,
                            contentDescription = "Next step",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                // Speed toggle chip
                TextButton(
                    onClick = onCycleSpeed,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = colorScheme.surfaceVariant,
                        contentColor = colorScheme.onSurface,
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(28.dp),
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

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
