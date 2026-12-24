package com.romit.liveboardtutor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.romit.liveboardtutor.data.BridgeStatus
import com.romit.liveboardtutor.data.ServerRunState
import com.romit.liveboardtutor.data.ThemeMode
import com.romit.liveboardtutor.ui.AppIcons
import com.romit.liveboardtutor.ui.theme.LocalBoardPalette

@Composable
fun TopStatusBar(
    lessonTitle: String,
    bridgeStatus: BridgeStatus,
    bridgeEnabled: Boolean,
    compactMode: Boolean,
    themeMode: ThemeMode,
    onOpenLessons: () -> Unit,
    onToggleBridge: (Boolean) -> Unit,
    onOpenBridgeSettings: () -> Unit,
    onCycleTheme: () -> Unit,
    onEnterFullscreen: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalBoardPalette.current
    val accentColor by animateColorAsState(
        targetValue = when (bridgeStatus.state) {
            ServerRunState.RUNNING -> palette.successGreen
            ServerRunState.STARTING -> palette.warnStatus
            ServerRunState.ERROR -> palette.warningTerracotta
            ServerRunState.STOPPED -> colorScheme.outline
        },
        label = "bridgeStatusColor",
    )
    val themeIcon = when (themeMode) {
        ThemeMode.WARM_PAPER -> AppIcons.Moon
        ThemeMode.MATTE_SLATE -> AppIcons.Sun
    }
    val themeContentDesc = when (themeMode) {
        ThemeMode.WARM_PAPER -> "Switch to Matte Slate"
        ThemeMode.MATTE_SLATE -> "Switch to Warm Paper"
    }
    val thumbOffset by animateDpAsState(
        targetValue = if (bridgeEnabled) 10.dp else 0.dp,
        label = "bridgeThumbOffset",
    )

    val buttonSize = if (compactMode) 32.dp else 36.dp
    val barVertPad = if (compactMode) 2.dp else 4.dp

    Surface(
        color = colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactMode) 2.dp else 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = barVertPad),
        ) {
            IconButton(
                onClick = onOpenLessons,
                modifier = Modifier.size(buttonSize),
            ) {
                Icon(
                    imageVector = AppIcons.Lessons,
                    contentDescription = "Lessons",
                    tint = colorScheme.onSurface,
                    modifier = Modifier.size(if (compactMode) 18.dp else 20.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp),
            ) {
                Text(
                    text = lessonTitle.ifBlank { "LiveBoard Tutor" },
                    style = if (compactMode) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compactMode) {
                    Text(
                        text = "LiveBoard Tutor",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            // Quick-access Local Bridge ON/OFF toggle pill (DoubtBubble style)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor.copy(alpha = if (bridgeEnabled) 0.14f else 0.10f))
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = if (bridgeEnabled) 0.42f else 0.28f),
                        shape = RoundedCornerShape(999.dp),
                    )
                    .clickable { onToggleBridge(!bridgeEnabled) }
                    .padding(horizontal = if (compactMode) 7.dp else 9.dp, vertical = if (compactMode) 4.dp else 5.dp),
            ) {
                // Mini toggle switch track + thumb
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .width(22.dp)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(
                            if (bridgeEnabled) accentColor.copy(alpha = 0.85f)
                            else colorScheme.outline.copy(alpha = 0.45f)
                        )
                        .padding(1.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .offset(x = thumbOffset)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
                Text(
                    text = bridgeStatus.pillText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                )
            }

            IconButton(
                onClick = onCycleTheme,
                modifier = Modifier.size(if (compactMode) 28.dp else 34.dp),
            ) {
                Icon(
                    imageVector = themeIcon,
                    contentDescription = themeContentDesc,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (compactMode) 16.dp else 18.dp),
                )
            }

            IconButton(
                onClick = onEnterFullscreen,
                modifier = Modifier.size(if (compactMode) 28.dp else 34.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Fullscreen,
                    contentDescription = "Enter full-screen",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (compactMode) 16.dp else 18.dp),
                )
            }

            IconButton(
                onClick = onOpenBridgeSettings,
                modifier = Modifier.size(if (compactMode) 28.dp else 34.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Settings,
                    contentDescription = "Bridge settings",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (compactMode) 16.dp else 18.dp),
                )
            }
        }
    }
}
