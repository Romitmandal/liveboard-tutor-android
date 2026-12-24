package com.romit.liveboardtutor.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.romit.liveboardtutor.data.DiagramAnchor
import com.romit.liveboardtutor.data.DiagramAnchorStore
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.ui.AppIcons
import com.romit.liveboardtutor.ui.theme.BoardFontFamily
import com.romit.liveboardtutor.ui.theme.LocalBoardPalette
import com.romit.liveboardtutor.ui.theme.UiFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

private data class PendingAnchorDraft(
    val x: Float,
    val y: Float,
    val w: Float? = null,
    val h: Float? = null,
    val editingIndex: Int? = null,
    val initialName: String = "",
    val initialLabel: String = "",
)

/**
 * Full-screen on-phone "Anchor Mode" editor dialog.
 * - Lists discovered diagrams from SAF `ScienceDiagrams` + `filesDir/diagrams/`.
 * - Tap on diagram to place a point anchor; drag to draw a focus box.
 * - Supports Preview Zoom, Delete Anchor, Undo, optional normalized grid, and atomic Save.
 */
@Composable
fun AnchorEditorDialog(
    diagramsFolderUri: String?,
    repository: LessonRepository,
    anchorStore: DiagramAnchorStore,
    onPickDiagramsFolder: () -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedDiagram by remember { mutableStateOf<String?>(null) }
    var diagramFiles by remember(diagramsFolderUri) { mutableStateOf<List<String>>(emptyList()) }
    var isLoadingList by remember(diagramsFolderUri) { mutableStateOf(true) }
    var anchorCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    fun refreshCounts(files: List<String>) {
        anchorCounts = files.associateWith { anchorStore.loadAnchors(it).size }
    }

    LaunchedEffect(diagramsFolderUri) {
        isLoadingList = true
        val files = withContext(Dispatchers.IO) {
            repository.listAvailableDiagrams(diagramsFolderUri)
        }
        diagramFiles = files
        refreshCounts(files)
        isLoadingList = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            val activeDiagram = selectedDiagram
            if (activeDiagram == null) {
                DiagramPickerListView(
                    files = diagramFiles,
                    anchorCounts = anchorCounts,
                    isLoading = isLoadingList,
                    onPickDiagramsFolder = onPickDiagramsFolder,
                    onSelectDiagram = { selectedDiagram = it },
                    onClose = onDismiss,
                )
            } else {
                DiagramAnchorCanvasEditor(
                    diagramName = activeDiagram,
                    diagramsFolderUri = diagramsFolderUri,
                    repository = repository,
                    anchorStore = anchorStore,
                    onBack = {
                        refreshCounts(diagramFiles)
                        selectedDiagram = null
                    },
                    onSaved = {
                        refreshCounts(diagramFiles)
                        onNotify("Saved anchors for $activeDiagram")
                    },
                )
            }
        }
    }
}

@Composable
private fun DiagramPickerListView(
    files: List<String>,
    anchorCounts: Map<String, Int>,
    isLoading: Boolean,
    onPickDiagramsFolder: () -> Unit,
    onSelectDiagram: (String) -> Unit,
    onClose: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalBoardPalette.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    text = "Diagram Anchors",
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = "Tap organs or drag focus boxes for auto-zoom teaching",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onClose) {
                Text("Close")
            }
        }
        HorizontalDivider(color = colorScheme.outlineVariant)

        when {
            isLoading -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "Scanning diagrams...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            files.isEmpty() -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Folder,
                        contentDescription = null,
                        tint = palette.accentBlue,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = "No diagrams found",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = "Select your ScienceDiagrams folder or upload images to filesDir/diagrams/ via POST /upload?target=diagrams.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onPickDiagramsFolder) {
                        Text("Choose ScienceDiagrams Folder")
                    }
                }
            }

            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                ) {
                    items(files, key = { it }) { fileName ->
                        val count = anchorCounts[fileName] ?: 0
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colorScheme.surface)
                                .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                .clickable { onSelectDiagram(fileName) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Folder,
                                contentDescription = null,
                                tint = if (count > 0) palette.successGreen else palette.accentBlue,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fileName,
                                    fontFamily = UiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (count > 0) "$count anchor(s) saved" else "No anchors yet — tap to author",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (count > 0) palette.successGreen else colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentBlue,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagramAnchorCanvasEditor(
    diagramName: String,
    diagramsFolderUri: String?,
    repository: LessonRepository,
    anchorStore: DiagramAnchorStore,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalBoardPalette.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var bitmap by remember(diagramName, diagramsFolderUri) { mutableStateOf<ImageBitmap?>(null) }
    var loadFailed by remember(diagramName, diagramsFolderUri) { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var dirty by remember { mutableStateOf(false) }
    var selectedAnchorIndex by remember { mutableIntStateOf(-1) }
    var pendingDraft by remember { mutableStateOf<PendingAnchorDraft?>(null) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var saveMessageIsError by remember { mutableStateOf(false) }
    var saveMessageIsWarn by remember { mutableStateOf(false) }

    val anchors = remember(diagramName) {
        mutableStateListOf<DiagramAnchor>().apply {
            addAll(anchorStore.loadAnchors(diagramName))
        }
    }
    val undoStack = remember(diagramName) { mutableStateListOf<List<DiagramAnchor>>() }

    fun pushUndoSnapshot() {
        undoStack.add(anchors.toList())
        if (undoStack.size > 30) {
            undoStack.removeAt(0)
        }
    }

    // Smooth Preview Zoom animation state
    val previewProgress = remember { Animatable(0f) }
    var previewTargetIndex by remember { mutableIntStateOf(-1) }
    var isPreviewing by remember { mutableStateOf(false) }

    // Live drag box preview (in container pixel coordinates)
    var dragStartPx by remember { mutableStateOf<Offset?>(null) }
    var dragCurrPx by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(diagramName, diagramsFolderUri) {
        loadFailed = false
        val decoded = withContext(Dispatchers.IO) {
            repository.loadImageBitmap(
                lessonId = null,
                rawRef = diagramName,
                diagramsTreeUri = diagramsFolderUri,
                maxDim = 1280,
            )
        }
        bitmap = decoded
        if (decoded == null) loadFailed = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Editor Header Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            TextButton(onClick = onBack) {
                Text("Back")
            }
            Text(
                text = diagramName,
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    runCatching {
                        anchorStore.saveAnchors(diagramName, anchors.toList())
                        dirty = false
                        saveMessageIsError = false
                        saveMessageIsWarn = false
                        saveMessage = "Saved ${anchors.size} anchor(s)"
                        onSaved()
                    }.onFailure { err ->
                        saveMessageIsError = true
                        saveMessageIsWarn = false
                        saveMessage = "Save failed: ${err.message}"
                    }
                },
                enabled = dirty || anchors.isNotEmpty(),
            ) {
                Text("Save")
            }
        }
        HorizontalDivider(color = colorScheme.outlineVariant)

        // Editor Action Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            OutlinedButton(
                onClick = { showGrid = !showGrid },
                modifier = Modifier.height(34.dp),
            ) {
                Text(if (showGrid) "Grid ON" else "Grid OFF", fontSize = 11.5.sp)
            }
            OutlinedButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        val prev = undoStack.removeAt(undoStack.lastIndex)
                        anchors.clear()
                        anchors.addAll(prev)
                        selectedAnchorIndex = -1
                        dirty = true
                    }
                },
                enabled = undoStack.isNotEmpty(),
                modifier = Modifier.height(34.dp),
            ) {
                Text("Undo", fontSize = 11.5.sp)
            }
            OutlinedButton(
                onClick = {
                    if (anchors.isEmpty() || isPreviewing) return@OutlinedButton
                    val idx = if (selectedAnchorIndex in anchors.indices) {
                        selectedAnchorIndex
                    } else {
                        ((previewTargetIndex + 1) % anchors.size)
                    }
                    previewTargetIndex = idx
                    isPreviewing = true
                    scope.launch {
                        previewProgress.snapTo(0f)
                        previewProgress.animateTo(1f, animationSpec = tween(520))
                        delay(1100L)
                        previewProgress.animateTo(0f, animationSpec = tween(480))
                        isPreviewing = false
                    }
                },
                enabled = anchors.isNotEmpty() && !isPreviewing,
                modifier = Modifier.height(34.dp),
            ) {
                Text(if (isPreviewing) "Zooming..." else "Preview Zoom", fontSize = 11.5.sp)
            }
        }

        if (!saveMessage.isNullOrBlank()) {
            Text(
                text = saveMessage.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    saveMessageIsError -> palette.warningTerracotta
                    saveMessageIsWarn -> palette.warnStatus
                    else -> palette.successGreen
                },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
            )
        }

        // Main Interactive Image Canvas
        val activeBmp = bitmap
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFFAF7F0))
                .border(1.dp, palette.imageCardBorder, RoundedCornerShape(12.dp))
                .padding(8.dp),
        ) {
            if (loadFailed) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(20.dp),
                ) {
                    Text(
                        text = "Failed to decode \"$diagramName\"",
                        fontFamily = UiFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.warningTerracotta,
                        textAlign = TextAlign.Center,
                    )
                    OutlinedButton(onClick = onBack) {
                        Text("Back to List")
                    }
                }
            } else if (activeBmp == null) {
                Text(
                    text = "Loading diagram...",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF6E6D66),
                )
            } else {
                val containerW = with(density) { maxWidth.toPx().coerceAtLeast(16f) }
                val containerH = with(density) { maxHeight.toPx().coerceAtLeast(16f) }
                val imgRect = remember(containerW, containerH, activeBmp) {
                    computeFitImageRect(containerW, containerH, activeBmp.width, activeBmp.height)
                }
                val dragThresholdPx = with(density) { 16.dp.toPx() }

                val pZoomT = previewProgress.value
                val previewAnchor = anchors.getOrNull(previewTargetIndex)
                val targetPose = remember(previewAnchor, imgRect, containerW, containerH) {
                    if (previewAnchor == null) {
                        CameraPose(1f, 0f, 0f)
                    } else {
                        val fx = imgRect.left + previewAnchor.x * imgRect.width
                        val fy = imgRect.top + previewAnchor.y * imgRect.height
                        val z = if (previewAnchor.isRegion) {
                            val rw = previewAnchor.w!! * imgRect.width * 1.32f
                            val rh = previewAnchor.h!! * imgRect.height * 1.32f
                            min(containerW / rw.coerceAtLeast(16f), containerH / rh.coerceAtLeast(16f))
                                .coerceIn(1.25f, 2.45f)
                        } else {
                            1.7f
                        }
                        computeClampedCameraPose(containerW, containerH, fx, fy, z)
                    }
                }
                val curScale = 1f + (targetPose.scale - 1f) * pZoomT
                val curTx = targetPose.tx * pZoomT
                val curTy = targetPose.ty * pZoomT

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(diagramName, imgRect, isPreviewing) {
                            if (isPreviewing) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                val start = down.position
                                if (!imgRect.contains(start)) return@awaitEachGesture
                                dragStartPx = start
                                dragCurrPx = start
                                var lastPos = start
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    lastPos = change.position
                                    dragCurrPx = lastPos
                                    change.consume()
                                    if (!change.pressed) break
                                }
                                dragStartPx = null
                                dragCurrPx = null

                                val dist = hypot(lastPos.x - start.x, lastPos.y - start.y)
                                val clampedEndX = lastPos.x.coerceIn(imgRect.left, imgRect.right)
                                val clampedEndY = lastPos.y.coerceIn(imgRect.top, imgRect.bottom)
                                if (dist < dragThresholdPx) {
                                    // Tap -> point anchor
                                    val nx = ((start.x - imgRect.left) / imgRect.width).coerceIn(0.01f, 0.99f)
                                    val ny = ((start.y - imgRect.top) / imgRect.height).coerceIn(0.01f, 0.99f)
                                    pendingDraft = PendingAnchorDraft(x = nx, y = ny)
                                } else {
                                    // Drag -> focus region box (stored center + width/height)
                                    val minX = minOf(start.x, clampedEndX)
                                    val maxX = maxOf(start.x, clampedEndX)
                                    val minY = minOf(start.y, clampedEndY)
                                    val maxY = maxOf(start.y, clampedEndY)
                                    val rw = ((maxX - minX) / imgRect.width).coerceIn(0.03f, 1f)
                                    val rh = ((maxY - minY) / imgRect.height).coerceIn(0.03f, 1f)
                                    val cx = (((minX + maxX) * 0.5f - imgRect.left) / imgRect.width).coerceIn(0.01f, 0.99f)
                                    val cy = (((minY + maxY) * 0.5f - imgRect.top) / imgRect.height).coerceIn(0.01f, 0.99f)
                                    pendingDraft = PendingAnchorDraft(x = cx, y = cy, w = rw, h = rh)
                                }
                            }
                        }
                        .graphicsLayer {
                            scaleX = curScale
                            scaleY = curScale
                            translationX = curTx
                            translationY = curTy
                            transformOrigin = TransformOrigin.Center
                        },
                ) {
                    Image(
                        bitmap = activeBmp,
                        contentDescription = diagramName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val invZoom = 1f / curScale.coerceAtLeast(1f)

                        // Optional faint normalized 10% grid
                        if (showGrid) {
                            val gridColor = Color(0xFF2F5D8C).copy(alpha = 0.16f)
                            for (i in 1..9) {
                                val f = i / 10f
                                val gx = imgRect.left + imgRect.width * f
                                val gy = imgRect.top + imgRect.height * f
                                drawLine(
                                    color = gridColor,
                                    start = Offset(gx, imgRect.top),
                                    end = Offset(gx, imgRect.bottom),
                                    strokeWidth = 0.9.dp.toPx() * invZoom,
                                )
                                drawLine(
                                    color = gridColor,
                                    start = Offset(imgRect.left, gy),
                                    end = Offset(imgRect.right, gy),
                                    strokeWidth = 0.9.dp.toPx() * invZoom,
                                )
                            }
                            drawRect(
                                color = Color(0xFF2F5D8C).copy(alpha = 0.30f),
                                topLeft = imgRect.topLeft,
                                size = imgRect.size,
                                style = Stroke(width = 1.dp.toPx() * invZoom),
                            )
                        }

                        // Authored anchors
                        anchors.forEachIndexed { idx, anchor ->
                            val isSelected = idx == selectedAnchorIndex || (isPreviewing && idx == previewTargetIndex)
                            val c = if (isSelected) Color(0xFFB04A3C) else Color(0xFF2F5D8C)
                            val px = imgRect.left + anchor.x * imgRect.width
                            val py = imgRect.top + anchor.y * imgRect.height
                            if (anchor.isRegion) {
                                val rw = anchor.w!! * imgRect.width
                                val rh = anchor.h!! * imgRect.height
                                val rect = Rect(px - rw * 0.5f, py - rh * 0.5f, px + rw * 0.5f, py + rh * 0.5f)
                                drawRoundRect(
                                    color = c.copy(alpha = if (isSelected) 0.18f else 0.10f),
                                    topLeft = rect.topLeft,
                                    size = rect.size,
                                    cornerRadius = CornerRadius(5.dp.toPx() * invZoom),
                                )
                                drawRoundRect(
                                    color = c.copy(alpha = 0.88f),
                                    topLeft = rect.topLeft,
                                    size = rect.size,
                                    cornerRadius = CornerRadius(5.dp.toPx() * invZoom),
                                    style = Stroke(width = (if (isSelected) 2.2f else 1.5f).dp.toPx() * invZoom),
                                )
                            } else {
                                drawCircle(
                                    color = c.copy(alpha = if (isSelected) 0.24f else 0.14f),
                                    radius = (if (isSelected) 13f else 10f).dp.toPx() * invZoom,
                                    center = Offset(px, py),
                                )
                                drawCircle(
                                    color = c.copy(alpha = 0.90f),
                                    radius = (if (isSelected) 13f else 10f).dp.toPx() * invZoom,
                                    center = Offset(px, py),
                                    style = Stroke(width = 1.6.dp.toPx() * invZoom),
                                )
                            }
                            drawCircle(
                                color = c,
                                radius = 3.6.dp.toPx() * invZoom,
                                center = Offset(px, py),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 1.4.dp.toPx() * invZoom,
                                center = Offset(px, py),
                            )
                        }

                        // Live drag focus box preview
                        val dStart = dragStartPx
                        val dCurr = dragCurrPx
                        if (dStart != null && dCurr != null && abs(dCurr.x - dStart.x) > 4f && abs(dCurr.y - dStart.y) > 4f) {
                            val left = minOf(dStart.x, dCurr.x).coerceIn(imgRect.left, imgRect.right)
                            val top = minOf(dStart.y, dCurr.y).coerceIn(imgRect.top, imgRect.bottom)
                            val right = maxOf(dStart.x, dCurr.x).coerceIn(imgRect.left, imgRect.right)
                            val bottom = maxOf(dStart.y, dCurr.y).coerceIn(imgRect.top, imgRect.bottom)
                            drawRoundRect(
                                color = Color(0xFF3F7554).copy(alpha = 0.15f),
                                topLeft = Offset(left, top),
                                size = Size(right - left, bottom - top),
                                cornerRadius = CornerRadius(5.dp.toPx()),
                            )
                            drawRoundRect(
                                color = Color(0xFF3F7554).copy(alpha = 0.90f),
                                topLeft = Offset(left, top),
                                size = Size(right - left, bottom - top),
                                cornerRadius = CornerRadius(5.dp.toPx()),
                                style = Stroke(width = 1.8.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }

        // Bottom hint & authored anchors chips list
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .height(126.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "Tap diagram = point anchor · Drag = focus box · Saved to filesDir/diagram_anchors/",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
            )
            if (anchors.isEmpty()) {
                Text(
                    text = "No anchors authored yet. Tap any organ above to add your first anchor.",
                    fontFamily = BoardFontFamily,
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    anchors.forEachIndexed { idx, anchor ->
                        val isSel = idx == selectedAnchorIndex
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isSel) palette.warningTerracotta.copy(alpha = 0.16f)
                                    else palette.accentBlue.copy(alpha = 0.10f)
                                )
                                .border(
                                    1.dp,
                                    if (isSel) palette.warningTerracotta else palette.accentBlue.copy(alpha = 0.35f),
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable {
                                    selectedAnchorIndex = if (isSel) -1 else idx
                                }
                                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        ) {
                            Text(
                                text = "${anchor.name}${if (anchor.isRegion) " □" else ""}",
                                fontFamily = UiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = colorScheme.onSurface,
                            )
                            IconButton(
                                onClick = {
                                    pushUndoSnapshot()
                                    anchors.removeAt(idx)
                                    selectedAnchorIndex = when {
                                        selectedAnchorIndex == idx -> -1
                                        idx < selectedAnchorIndex -> selectedAnchorIndex - 1
                                        else -> selectedAnchorIndex
                                    }
                                    previewTargetIndex = when {
                                        previewTargetIndex == idx -> -1
                                        idx < previewTargetIndex -> previewTargetIndex - 1
                                        else -> previewTargetIndex
                                    }
                                    dirty = true
                                    saveMessageIsError = false
                                    saveMessageIsWarn = true
                                    saveMessage = "Unsaved changes — tap Save to persist"
                                },
                                modifier = Modifier.size(22.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.Trash,
                                    contentDescription = "Delete anchor ${anchor.name}",
                                    tint = palette.warningTerracotta,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Inline Naming Dialog when user taps/drags on diagram
    val draft = pendingDraft
    if (draft != null) {
        AnchorNamePromptDialog(
            draft = draft,
            onDismiss = { pendingDraft = null },
            onConfirm = { rawName, rawLabel ->
                val normName = DiagramAnchorStore.normalizeAnchorName(rawName)
                if (normName.isNotEmpty()) {
                    pushUndoSnapshot()
                    val newAnchor = DiagramAnchor(
                        name = normName,
                        x = draft.x,
                        y = draft.y,
                        w = draft.w,
                        h = draft.h,
                        label = rawLabel.trim().takeIf { it.isNotEmpty() },
                    )
                    val existingIdx = anchors.indexOfFirst { it.name == normName }
                    if (existingIdx >= 0) {
                        anchors[existingIdx] = newAnchor
                        selectedAnchorIndex = existingIdx
                    } else {
                        anchors.add(newAnchor)
                        selectedAnchorIndex = anchors.lastIndex
                    }
                    dirty = true
                    saveMessageIsError = false
                    saveMessageIsWarn = true
                    saveMessage = "Unsaved changes — tap Save to persist"
                }
                pendingDraft = null
            },
        )
    }
}

@Composable
private fun AnchorNamePromptDialog(
    draft: PendingAnchorDraft,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var nameInput by remember(draft) { mutableStateOf(draft.initialName) }
    var labelInput by remember(draft) { mutableStateOf(draft.initialLabel) }
    val normalizedPreview = DiagramAnchorStore.normalizeAnchorName(nameInput)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (draft.w != null && draft.h != null) "Name Focus Region" else "Name Point Anchor")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Normalized center: (${String.format(Locale.US, "%.2f", draft.x)}, ${String.format(Locale.US, "%.2f", draft.y)})" +
                        if (draft.w != null && draft.h != null) {
                            " · box ${String.format(Locale.US, "%.2f", draft.w)}×${String.format(Locale.US, "%.2f", draft.h)}"
                        } else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Anchor name (e.g. stomach)") },
                    supportingText = {
                        if (nameInput.isNotBlank()) {
                            Text("Saved key: $normalizedPreview")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    label = { Text("Display label (optional, Hindi/EN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput, labelInput) },
                enabled = normalizedPreview.isNotEmpty(),
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
