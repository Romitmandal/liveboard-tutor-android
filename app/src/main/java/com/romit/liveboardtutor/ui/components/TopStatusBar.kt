package com.romit.liveboardtutor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.romit.liveboardtutor.data.BridgeStatus
import com.romit.liveboardtutor.data.ServerRunState
import com.romit.liveboardtutor.data.ThemeMode
import com.romit.liveboardtutor.ui.AppIcons
import com.romit.liveboardtutor.ui.theme.AmberWarn
import com.romit.liveboardtutor.ui.theme.EmeraldAccent
import com.romit.liveboardtutor.ui.theme.RoseError

@Composable
fun TopStatusBar(
    lessonTitle: String,
    bridgeStatus: BridgeStatus,
    themeMode: ThemeMode,
    onOpenLessons: () -> Unit,
    onOpenBridgeSettings: () -> Unit,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val dotColor = when (bridgeStatus.state) {
        ServerRunState.RUNNING -> EmeraldAccent
        ServerRunState.STARTING -> AmberWarn
        ServerRunState.ERROR -> RoseError
        ServerRunState.STOPPED -> colorScheme.outline
    }
    val themeIcon = when (themeMode) {
        ThemeMode.SYSTEM -> AppIcons.AutoTheme
        ThemeMode.LIGHT -> AppIcons.Sun
        ThemeMode.DARK -> AppIcons.Moon
    }

    Surface(
        color = colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            IconButton(
                onClick = onOpenLessons,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Lessons,
                    contentDescription = "Lessons",
                    tint = colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp),
            ) {
                Text(
                    text = lessonTitle.ifBlank { "LiveBoard Tutor" },
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "LiveBoard Tutor",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            // Subtle interactive bridge indicator pill ("Bridge Ready :8085")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(dotColor.copy(alpha = 0.13f))
                    .border(1.dp, dotColor.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenBridgeSettings)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = bridgeStatus.pillText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                )
            }

            IconButton(
                onClick = onCycleTheme,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = themeIcon,
                    contentDescription = "Switch theme",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            IconButton(
                onClick = onOpenBridgeSettings,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Settings,
                    contentDescription = "Bridge settings",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
