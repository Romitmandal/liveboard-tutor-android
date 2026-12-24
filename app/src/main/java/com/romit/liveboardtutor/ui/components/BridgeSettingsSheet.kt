package com.romit.liveboardtutor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romit.liveboardtutor.data.BridgePreferences
import com.romit.liveboardtutor.data.BridgeStatus
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.ServerRunState
import com.romit.liveboardtutor.data.ThemeMode
import com.romit.liveboardtutor.ui.AppIcons
import com.romit.liveboardtutor.ui.theme.LocalBoardPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BridgeSettingsSheet(
    bridgeStatus: BridgeStatus,
    bridgeEnabled: Boolean,
    themeMode: ThemeMode,
    diagramsFolderUri: String?,
    diagramsFolderLabel: String,
    autoPlayOnDraw: Boolean,
    repository: LessonRepository,
    onDismiss: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleBridge: (Boolean) -> Unit,
    onApplyPort: (Int) -> Unit,
    onPickDiagramsFolder: () -> Unit,
    onResetDiagramsFolder: () -> Unit,
    onOpenAnchorEditor: () -> Unit,
    onToggleAutoPlay: (Boolean) -> Unit,
    onNotify: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalBoardPalette.current
    val clipboard = LocalClipboardManager.current

    var portInput by remember(bridgeStatus.port) { mutableStateOf(bridgeStatus.port.toString()) }
    var portError by remember { mutableStateOf<String?>(null) }
    var diagramCount by remember(diagramsFolderUri) { mutableIntStateOf(0) }

    LaunchedEffect(diagramsFolderUri) {
        diagramCount = withContext(Dispatchers.IO) {
            repository.countDiagramsInFolder(diagramsFolderUri)
        }
    }

    val statusColor = when (bridgeStatus.state) {
        ServerRunState.RUNNING -> palette.successGreen
        ServerRunState.STARTING -> palette.warnStatus
        ServerRunState.ERROR -> palette.warningTerracotta
        ServerRunState.STOPPED -> colorScheme.outline
    }

    val curlPing = "curl http://127.0.0.1:${bridgeStatus.port}/ping"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surface,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            // Prominent Local Bridge ON/OFF toggle row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(statusColor.copy(alpha = 0.10f))
                    .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Column {
                        Text(
                            text = "Local Bridge",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = "${bridgeStatus.pillText} · 127.0.0.1:${bridgeStatus.port}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = bridgeEnabled,
                    onCheckedChange = onToggleBridge,
                )
            }

            if (!bridgeStatus.errorMessage.isNullOrBlank()) {
                Text(
                    text = "Error: ${bridgeStatus.errorMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.error.copy(alpha = 0.10f))
                        .padding(10.dp),
                )
            }

            // Port configuration
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { raw ->
                        portInput = raw.filter { it.isDigit() }.take(5)
                        portError = null
                    },
                    label = { Text("Port (1024–65535)") },
                    singleLine = true,
                    isError = portError != null,
                    supportingText = portError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val parsed = portInput.toIntOrNull()
                        if (parsed == null || parsed !in BridgePreferences.MIN_PORT..BridgePreferences.MAX_PORT) {
                            portError = "Use 1024–65535"
                        } else {
                            onApplyPort(parsed)
                        }
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text("Apply")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-play on POST /draw",
                        style = MaterialTheme.typography.titleSmall,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = "Start animating immediately when Termux sends a lesson.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = autoPlayOnDraw, onCheckedChange = onToggleAutoPlay)
            }

            // Anti-LED matte board theme selector (persisted in BridgePreferences)
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Board Theme",
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = mode == themeMode
                        if (selected) {
                            Button(
                                onClick = { onSelectTheme(mode) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(mode.displayName)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onSelectTheme(mode) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(mode.displayName)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // ScienceDiagrams folder picker
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Folder,
                        contentDescription = "Diagrams Folder",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Diagrams Folder",
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = "$diagramsFolderLabel · $diagramCount image(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = onPickDiagramsFolder,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Choose Folder")
                    }
                    if (!diagramsFolderUri.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onResetDiagramsFolder,
                        ) {
                            Text("Use Default")
                        }
                    }
                }
                Button(
                    onClick = onOpenAnchorEditor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Diagram Anchors (Anchor Mode)")
                }
                Text(
                    text = "Elements with type \"image\" resolve imagePath from the lesson folder first, then filesDir/diagrams/ or this selected ScienceDiagrams directory.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Quick stats & endpoints
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Requests: ${bridgeStatus.requestCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Last: ${bridgeStatus.lastEndpointHit ?: "—"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Text("Endpoints", style = MaterialTheme.typography.titleSmall, color = colorScheme.onSurface)
                EndpointRow("GET  /ping", "Health check")
                EndpointRow("GET  /state", "Active step & visible elements")
                EndpointRow("POST /pause", "Pause audio + stroke animation")
                EndpointRow("POST /draw", "Save lesson.json & play")
                EndpointRow("POST /insert-step", "Insert doubt/sub-step")
                EndpointRow("POST /resume", "Resume playback (helper)")
                EndpointRow("POST /upload", "?lessonId= or target=diagrams")
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.background)
                    .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Text(
                    text = curlPing,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    color = colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(curlPing))
                        onNotify("Copied curl command")
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Copy,
                        contentDescription = "Copy curl command",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EndpointRow(endpoint: String, desc: String) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = endpoint,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = colorScheme.primary,
        )
        Text(
            text = desc,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}
