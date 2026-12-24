package com.romit.liveboardtutor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.romit.liveboardtutor.data.BlockTiming
import com.romit.liveboardtutor.data.CUE_LEAD_IN_MS
import com.romit.liveboardtutor.data.DiagramAnchorStore
import com.romit.liveboardtutor.data.DiagramFocusEvent
import com.romit.liveboardtutor.data.ElementPacing
import com.romit.liveboardtutor.data.LessonParser
import com.romit.liveboardtutor.data.LessonStep
import com.romit.liveboardtutor.data.MarkerEasing
import com.romit.liveboardtutor.data.NotebookBlock
import com.romit.liveboardtutor.ui.AppIcons
import com.romit.liveboardtutor.ui.canvas.ReusablePathDrawer
import com.romit.liveboardtutor.ui.theme.BoardFontFamily
import com.romit.liveboardtutor.ui.theme.BoardPalette
import com.romit.liveboardtutor.ui.theme.UiFontFamily
import com.romit.liveboardtutor.ui.theme.harmonizeElementColor
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

internal data class CameraPose(
    val scale: Float = 1f,
    val tx: Float = 0f,
    val ty: Float = 0f,
)

private data class ResolvedFocusCue(
    val event: DiagramFocusEvent,
    val x: Float,
    val y: Float,
    val w: Float?,
    val h: Float?,
    val isRegion: Boolean,
    val label: String?,
    val accent: Color,
    val targetZoom: Float,
    val startMs: Long,
    val endMs: Long,
    val labelLayout: TextLayoutResult?,
    val leaderPath: Path,
    val tipPos: Offset,
    val tipAngleRad: Float,
    val anchorPos: Offset,
    val regionRect: Rect?,
    val flipLeft: Boolean,
)

/**
 * Computes the exact displayed image rectangle for `ContentScale.Fit` inside `[containerW] x [containerH]`.
 */
internal fun computeFitImageRect(
    containerW: Float,
    containerH: Float,
    imageW: Int,
    imageH: Int,
): Rect {
    if (containerW <= 0f || containerH <= 0f || imageW <= 0 || imageH <= 0) {
        return Rect(0f, 0f, containerW.coerceAtLeast(1f), containerH.coerceAtLeast(1f))
    }
    val iw = imageW.toFloat()
    val ih = imageH.toFloat()
    val fitScale = min(containerW / iw, containerH / ih)
    val dispW = iw * fitScale
    val dispH = ih * fitScale
    val left = (containerW - dispW) * 0.5f
    val top = (containerH - dispH) * 0.5f
    return Rect(left, top, left + dispW, top + dispH)
}

/**
 * Computes a clamped center-pivot camera pose so `(focusX, focusY)` moves toward viewport center
 * without exposing blank space beyond the container edges.
 */
internal fun computeClampedCameraPose(
    containerW: Float,
    containerH: Float,
    focusX: Float,
    focusY: Float,
    zoom: Float,
): CameraPose {
    val s = zoom.coerceIn(1f, 2.8f)
    if (s <= 1.001f || containerW <= 1f || containerH <= 1f) {
        return CameraPose(1f, 0f, 0f)
    }
    val pivotX = containerW * 0.5f
    val pivotY = containerH * 0.5f
    val rawTx = (pivotX - focusX) * s
    val rawTy = (pivotY - focusY) * s
    val maxTx = (containerW * (s - 1f)) * 0.5f
    val maxTy = (containerH * (s - 1f)) * 0.5f
    return CameraPose(
        scale = s,
        tx = rawTx.coerceIn(-maxTx, maxTx),
        ty = rawTy.coerceIn(-maxTy, maxTy),
    )
}

private fun lerpPose(a: CameraPose, b: CameraPose, t: Float): CameraPose {
    val clamped = t.coerceIn(0f, 1f)
    return CameraPose(
        scale = a.scale + (b.scale - a.scale) * clamped,
        tx = a.tx + (b.tx - a.tx) * clamped,
        ty = a.ty + (b.ty - a.ty) * clamped,
    )
}

/**
 * Renders a notebook `diagram` block.
 * - If `block.focusEvents` is null/empty (or image not loaded yet), renders identically to v1.4.0.
 * - If `block.focusEvents` is present and image is loaded, places Layer 1 (`Image`), Layer 2
 *   (highlight ring / soft focus region), and Layer 3 (animated leader arrow + anchor dot +
 *   Devanagari-safe callout label) inside **one single `graphicsLayer`** camera matrix with
 *   constant screen stroke weights (`stroke / zoomScale`), smooth clock-driven zoom/pan, and
 *   non-blocking manual pinch-zoom + `Reset View` chip.
 */
@Composable
internal fun InteractiveDiagramBlock(
    block: NotebookBlock,
    palette: BoardPalette,
    loadedImage: ImageBitmap?,
    anchorStore: DiagramAnchorStore,
    step: LessonStep?,
    blockTiming: BlockTiming?,
    durationMs: Long,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    isDwelling: Boolean,
    renderPositionMsProvider: () -> Long,
    progressProvider: () -> Float,
    textMeasurer: TextMeasurer,
    showResetChip: Boolean = true,
    resetViewTrigger: Int = 0,
    onManualZoomChanged: ((String, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val safeRatio = block.aspectRatio.takeIf { it.isFinite() && it > 0f }?.coerceIn(0.55f, 3.0f) ?: 1.45f
    val cardShape = RoundedCornerShape(10.dp)
    // Always keep clean Warm Paper card backing so white-background NCERT diagrams stay crisp on Matte Slate
    val darkCardText = Color(0xFF2D2D2D)
    val mutedCardText = Color(0xFF6E6D66)

    val focusEvents = block.focusEvents
    val hasInteractive = !focusEvents.isNullOrEmpty() && loadedImage != null

    // Observe live anchor updates from on-phone Anchor Mode editor
    val anchorRevision by anchorStore.revision.collectAsStateWithLifecycle()
    val anchorMap = remember(block.imagePath, anchorRevision) {
        anchorStore.loadAnchorMap(block.imagePath)
    }

    // Manual pinch-zoom/pan state (resets cleanly via Reset View chip)
    var manualMode by remember(block.id) { mutableStateOf(false) }
    var manualScale by remember(block.id) { mutableFloatStateOf(1f) }
    var manualTx by remember(block.id) { mutableFloatStateOf(0f) }
    var manualTy by remember(block.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(block.id, manualMode) {
        onManualZoomChanged?.invoke(block.id, manualMode)
    }
    DisposableEffect(block.id) {
        onDispose {
            onManualZoomChanged?.invoke(block.id, false)
        }
    }
    LaunchedEffect(resetViewTrigger) {
        if (resetViewTrigger > 0 && manualMode) {
            manualMode = false
            manualScale = 1f
            manualTx = 0f
            manualTy = 0f
        }
    }

    val density = LocalDensity.current
    val pathDrawer = remember { ReusablePathDrawer() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val t = (progressProvider() * 1.4f).coerceIn(0f, 1f)
                alpha = t
                val s = 0.96f + 0.04f * t
                scaleX = s
                scaleY = s
            },
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(safeRatio)
                .clip(cardShape)
                .background(palette.imageCardBg)
                .border(1.dp, palette.imageCardBorder, cardShape)
                .padding(8.dp),
        ) {
            if (loadedImage == null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Folder,
                        contentDescription = null,
                        tint = Color(0xFF2F5D8C).copy(alpha = 0.72f),
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = block.imagePath ?: "Diagram",
                        fontFamily = BoardFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = darkCardText,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Pick ScienceDiagrams folder in Bridge settings or upload via /upload",
                        fontFamily = UiFontFamily,
                        fontSize = 11.sp,
                        color = mutedCardText,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else if (!hasInteractive) {
                // Classic v1.4.0 static diagram card (zero overhead)
                Image(
                    bitmap = loadedImage,
                    contentDescription = block.caption ?: block.imagePath ?: "NCERT Diagram",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val containerW = with(density) { maxWidth.toPx().coerceAtLeast(16f) }
                val containerH = with(density) { maxHeight.toPx().coerceAtLeast(16f) }
                val isNarrow = maxWidth < 300.dp

                // Light card overlay palette (always high contrast over Warm Paper NCERT card backing)
                val labelStyle = remember(isNarrow) {
                    TextStyle(
                        fontFamily = BoardFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isNarrow) 12.sp else 13.sp,
                        lineHeight = if (isNarrow) 17.sp else 18.5.sp,
                        color = Color(0xFF2D2D2D),
                        platformStyle = PlatformTextStyle(includeFontPadding = true),
                    )
                }

                // Resolve anchors, timings, TextLayoutResults, and leader paths ONCE per layout/anchor change
                val resolvedCues = remember(
                    focusEvents,
                    anchorMap,
                    containerW,
                    containerH,
                    loadedImage,
                    step,
                    blockTiming,
                    durationMs,
                    labelStyle,
                    palette.isDark,
                    density,
                    textMeasurer,
                ) {
                    val imgRect = computeFitImageRect(containerW, containerH, loadedImage.width, loadedImage.height)
                    val lightRefPalette = palette.copy(isDark = false)
                    val blockStartMs = blockTiming?.startMs ?: 0L
                    val blockEndMs = blockTiming?.endMs ?: durationMs.coerceAtLeast(blockStartMs + 1500L)
                    val blockSpanMs = (blockEndMs - blockStartMs).coerceAtLeast(800L)

                    // First filter strictly resolvable events (gracefully skip missing anchor names!)
                    val matched = focusEvents!!.mapNotNull { ev ->
                        val normKey = DiagramAnchorStore.normalizeAnchorName(ev.anchor)
                        val saved = if (normKey.isNotEmpty()) anchorMap[normKey] else null
                        val cx = saved?.x ?: ev.x ?: return@mapNotNull null
                        val cy = saved?.y ?: ev.y ?: return@mapNotNull null
                        val rw = saved?.w ?: ev.w
                        val rh = saved?.h ?: ev.h
                        val isReg = rw != null && rh != null && rw > 0.005f && rh > 0.005f
                        val displayLabel = ev.label?.takeIf { it.isNotBlank() }
                            ?: saved?.label?.takeIf { it.isNotBlank() }
                        val rawAccent = if (!ev.colorHex.isNullOrBlank()) {
                            LessonParser.parseColor(ev.colorHex, Color(0xFFB04A3C))
                        } else {
                            Color(0xFFB04A3C)
                        }
                        val harmonized = harmonizeElementColor(rawAccent, lightRefPalette)
                        Quadruple(ev, cx to cy, if (isReg) (rw!! to rh!!) else null, displayLabel to harmonized)
                    }

                    if (matched.isEmpty()) return@remember emptyList<ResolvedFocusCue>()

                    val count = matched.size
                    val slotMs = blockSpanMs / count.toLong()
                    val leaderLenPx = with(density) { (if (isNarrow) 28.dp else 36.dp).toPx() }
                    val labelMaxW = (containerW * (if (isNarrow) 0.44f else 0.38f)).toInt().coerceAtLeast(72)

                    matched.mapIndexed { idx, (ev, center, sizeOpt, labelAndColor) ->
                        val (ax, ay) = center
                        val (displayLabel, accent) = labelAndColor

                        val startMatch = ev.speechAnchor?.startWord?.takeIf { it.isNotBlank() }?.let { query ->
                            step?.words?.takeIf { it.isNotEmpty() }?.let { words ->
                                ElementPacing.findWordMatch(words, query, searchFrom = 0)
                            }
                        }
                        val endMatch = ev.speechAnchor?.endWord?.takeIf { it.isNotBlank() }?.let { query ->
                            step?.words?.takeIf { it.isNotEmpty() }?.let { words ->
                                ElementPacing.findWordMatch(words, query, searchFrom = startMatch?.startIndex ?: 0)
                            }
                        }

                        val evStartMs = when {
                            ev.startMs != null -> ev.startMs
                            startMatch != null -> (startMatch.startMs - CUE_LEAD_IN_MS).coerceAtLeast(0L)
                            ev.startFrac != null -> blockStartMs + (ev.startFrac.coerceIn(0f, 0.99f) * blockSpanMs).toLong()
                            else -> blockStartMs + idx * slotMs
                        }.coerceAtLeast(0L)

                        val evEndMs = when {
                            ev.endMs != null && ev.endMs > evStartMs -> ev.endMs
                            endMatch != null && endMatch.endMs > evStartMs -> endMatch.endMs
                            ev.endFrac != null -> maxOf(evStartMs + 450L, blockStartMs + (ev.endFrac.coerceIn(0.01f, 1f) * blockSpanMs).toLong())
                            else -> evStartMs + slotMs.coerceAtLeast(700L)
                        }.coerceAtLeast(evStartMs + 450L)

                        val px = imgRect.left + ax.coerceIn(0f, 1f) * imgRect.width
                        val py = imgRect.top + ay.coerceIn(0f, 1f) * imgRect.height
                        val regionRect = sizeOpt?.let { (rw, rh) ->
                            val hw = rw.coerceIn(0.01f, 1f) * imgRect.width * 0.5f
                            val hh = rh.coerceIn(0.01f, 1f) * imgRect.height * 0.5f
                            Rect(
                                left = (px - hw).coerceIn(imgRect.left, imgRect.right - 4f),
                                top = (py - hh).coerceIn(imgRect.top, imgRect.bottom - 4f),
                                right = (px + hw).coerceIn(imgRect.left + 4f, imgRect.right),
                                bottom = (py + hh).coerceIn(imgRect.top + 4f, imgRect.bottom),
                            )
                        }

                        // Target zoom with ~12–18% breathing padding for region boxes
                        val targetZoom = when {
                            ev.zoom != null -> ev.zoom.coerceIn(1.0f, 2.6f)
                            regionRect != null -> {
                                val fitZ = min(
                                    containerW / (regionRect.width * 1.32f).coerceAtLeast(16f),
                                    containerH / (regionRect.height * 1.32f).coerceAtLeast(16f),
                                )
                                fitZ.coerceIn(1.25f, 2.45f)
                            }
                            else -> 1.60f
                        }

                        // Smart edge-flip so leader arrow + callout label always point toward the side with more space
                        val flipLeft = if (regionRect != null) {
                            (regionRect.left - imgRect.left) > (imgRect.right - regionRect.right)
                        } else {
                            ax > 0.54f
                        }
                        val dyDir = when {
                            ay < 0.28f -> 0.52f
                            ay > 0.74f -> -0.52f
                            else -> -0.26f
                        }
                        val dxDir = if (flipLeft) -1f else 1f
                        val startOffset = if (regionRect != null) {
                            Offset(
                                x = if (flipLeft) regionRect.left else regionRect.right,
                                y = py,
                            )
                        } else {
                            Offset(px, py)
                        }
                        val tipX = (startOffset.x + dxDir * leaderLenPx * 0.92f).coerceIn(12f, containerW - 12f)
                        val tipY = (startOffset.y + dyDir * leaderLenPx).coerceIn(16f, containerH - 16f)
                        val ctrlX = (startOffset.x + tipX) * 0.5f
                        val ctrlY = startOffset.y + (tipY - startOffset.y) * 0.22f
                        val leaderPath = Path().apply {
                            moveTo(startOffset.x, startOffset.y)
                            quadraticTo(ctrlX, ctrlY, tipX, tipY)
                        }
                        val tipAngle = atan2(tipY - ctrlY, tipX - ctrlX)

                        val layout = displayLabel?.let { lbl ->
                            textMeasurer.measure(
                                text = lbl,
                                style = labelStyle,
                                constraints = Constraints(maxWidth = labelMaxW),
                            )
                        }

                        ResolvedFocusCue(
                            event = ev,
                            x = ax,
                            y = ay,
                            w = sizeOpt?.first,
                            h = sizeOpt?.second,
                            isRegion = regionRect != null,
                            label = displayLabel,
                            accent = accent,
                            targetZoom = targetZoom,
                            startMs = evStartMs,
                            endMs = evEndMs,
                            labelLayout = layout,
                            leaderPath = leaderPath,
                            tipPos = Offset(tipX, tipY),
                            tipAngleRad = tipAngle,
                            anchorPos = Offset(px, py),
                            regionRect = regionRect,
                            flipLeft = flipLeft,
                        )
                    }
                }

                // Pure deterministic camera + overlay evaluator driven by the MediaPlayer master clock
                fun evaluateCamera(posMs: Long): Pair<CameraPose, Pair<ResolvedFocusCue?, Float>> {
                    if (!isActiveStep || isDwelling || resolvedCues.isEmpty()) {
                        return CameraPose(1f, 0f, 0f) to (null to 0f)
                    }
                    val fit = CameraPose(1f, 0f, 0f)
                    for (i in resolvedCues.indices) {
                        val cue = resolvedCues[i]
                        val cueDur = (cue.endMs - cue.startMs).coerceAtLeast(450L)
                        val transMs = minOf(560L, (cueDur * 0.28f).toLong().coerceAtLeast(280L))
                        val targetPose = computeClampedCameraPose(
                            containerW = containerW,
                            containerH = containerH,
                            focusX = cue.anchorPos.x,
                            focusY = cue.anchorPos.y,
                            zoom = cue.targetZoom,
                        )

                        if (posMs in cue.startMs..cue.endMs) {
                            val localMs = posMs - cue.startMs
                            val localFrac = (localMs.toFloat() / cueDur.toFloat()).coerceIn(0f, 1f)
                            val prevCue = resolvedCues.getOrNull(i - 1)
                            val fromPose = if (prevCue != null && (cue.startMs - prevCue.endMs) <= 420L) {
                                computeClampedCameraPose(
                                    containerW = containerW,
                                    containerH = containerH,
                                    focusX = prevCue.anchorPos.x,
                                    focusY = prevCue.anchorPos.y,
                                    zoom = prevCue.targetZoom,
                                )
                            } else {
                                fit
                            }
                            val pose = if (localMs < transMs) {
                                val et = MarkerEasing.transform((localMs.toFloat() / transMs.toFloat()).coerceIn(0f, 1f))
                                lerpPose(fromPose, targetPose, et)
                            } else {
                                targetPose
                            }
                            return pose to (cue to localFrac)
                        }

                        // Smooth zoom-out after the cue finishes (if no adjacent cue immediately follows)
                        val nextCue = resolvedCues.getOrNull(i + 1)
                        val hasImmediateNext = nextCue != null && (nextCue.startMs - cue.endMs) <= 420L
                        if (!hasImmediateNext && posMs > cue.endMs && posMs <= cue.endMs + transMs) {
                            val outT = MarkerEasing.transform(
                                ((posMs - cue.endMs).toFloat() / transMs.toFloat()).coerceIn(0f, 1f)
                            )
                            return lerpPose(targetPose, fit, outT) to (null to 0f)
                        }
                    }
                    return fit to (null to 0f)
                }

                // Non-blocking pinch-zoom/pan gesture detector:
                // NEVER steals single-finger vertical scroll while diagram is at 1.0x!
                val latestEvaluateCamera by rememberUpdatedState<(Long) -> Pair<CameraPose, Pair<ResolvedFocusCue?, Float>>> { posMs ->
                    evaluateCamera(posMs)
                }
                val latestPosProvider by rememberUpdatedState(renderPositionMsProvider)
                val gestureModifier = Modifier.pointerInput(block.id, containerW, containerH) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2 || (manualMode && manualScale > 1.02f)) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val hasChange = zoomChange != 1f || panChange != Offset.Zero
                                if (hasChange && (pressedCount >= 2 || manualScale > 1.02f)) {
                                    if (!manualMode && pressedCount >= 2) {
                                        val (autoPose, _) = latestEvaluateCamera(latestPosProvider())
                                        manualScale = autoPose.scale
                                        manualTx = autoPose.tx
                                        manualTy = autoPose.ty
                                        manualMode = true
                                    }
                                    if (manualMode) {
                                        val newScale = (manualScale * zoomChange).coerceIn(1f, 3.2f)
                                        if (newScale <= 1.02f) {
                                            manualMode = false
                                            manualScale = 1f
                                            manualTx = 0f
                                            manualTy = 0f
                                        } else {
                                            val maxTx = (containerW * (newScale - 1f)) * 0.5f
                                            val maxTy = (containerH * (newScale - 1f)) * 0.5f
                                            manualScale = newScale
                                            manualTx = (manualTx + panChange.x).coerceIn(-maxTx, maxTx)
                                            manualTy = (manualTy + panChange.y).coerceIn(-maxTy, maxTy)
                                        }
                                        event.changes.forEach { if (it.pressed) it.consume() }
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(gestureModifier)
                        // SINGLE unified graphicsLayer for Layer 1 (Image) + Layer 2 (Ring/Box) + Layer 3 (Arrow/Label)
                        .graphicsLayer {
                            val pose = if (manualMode) {
                                CameraPose(manualScale, manualTx, manualTy)
                            } else {
                                evaluateCamera(renderPositionMsProvider()).first
                            }
                            scaleX = pose.scale
                            scaleY = pose.scale
                            translationX = pose.tx
                            translationY = pose.ty
                            transformOrigin = TransformOrigin.Center
                        },
                ) {
                    // Layer 1: NCERT Image
                    Image(
                        bitmap = loadedImage,
                        contentDescription = block.caption ?: block.imagePath ?: "NCERT Diagram",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Layers 2 & 3: Translucent highlight ring/region + leader arrow + anchor dot + callout label
                    // All stroke widths & sizes are divided by active zoom scale to stay crisp!
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val (autoPose, cueInfo) = evaluateCamera(renderPositionMsProvider())
                        val activePose = if (manualMode) CameraPose(manualScale, manualTx, manualTy) else autoPose
                        val activeZoom = activePose.scale
                        val invZoom = 1f / activeZoom.coerceAtLeast(1f)
                        val cue = cueInfo.first ?: return@Canvas
                        val localFrac = cueInfo.second
                        if (localFrac <= 0.01f) return@Canvas

                        // Stage 1 (0.00..0.28): Soft anchor dot + translucent highlight ring / region box
                        val stage1T = MarkerEasing.transform((localFrac / 0.28f).coerceIn(0f, 1f))
                        if (cue.regionRect != null) {
                            val rr = cue.regionRect
                            drawRoundRect(
                                color = cue.accent.copy(alpha = 0.14f * stage1T),
                                topLeft = rr.topLeft,
                                size = rr.size,
                                cornerRadius = CornerRadius(6.dp.toPx() * invZoom),
                            )
                            drawRoundRect(
                                color = cue.accent.copy(alpha = 0.86f * stage1T),
                                topLeft = rr.topLeft,
                                size = rr.size,
                                cornerRadius = CornerRadius(6.dp.toPx() * invZoom),
                                style = Stroke(width = 2.2.dp.toPx() * invZoom),
                            )
                        } else {
                            val ringRadius = (16.dp.toPx() * (0.72f + 0.28f * stage1T)) * invZoom
                            drawCircle(
                                color = cue.accent.copy(alpha = 0.16f * stage1T),
                                radius = ringRadius,
                                center = cue.anchorPos,
                            )
                            drawCircle(
                                color = cue.accent.copy(alpha = 0.85f * stage1T),
                                radius = ringRadius,
                                center = cue.anchorPos,
                                style = Stroke(width = 2.0.dp.toPx() * invZoom),
                            )
                        }
                        // Crisp center dot
                        drawCircle(
                            color = cue.accent.copy(alpha = 0.96f * stage1T),
                            radius = 4.0.dp.toPx() * invZoom,
                            center = cue.anchorPos,
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.92f * stage1T),
                            radius = 1.8.dp.toPx() * invZoom,
                            center = cue.anchorPos,
                        )

                        // Stage 2 (0.18..0.52): Hand-drawn leader line extends via PathMeasure.getSegment
                        val stage2T = MarkerEasing.transform(((localFrac - 0.18f) / 0.34f).coerceIn(0f, 1f))
                        if (stage2T > 0.01f) {
                            pathDrawer.measureSegment(cue.leaderPath, stage2T)?.let { seg ->
                                drawPath(
                                    path = seg,
                                    color = cue.accent.copy(alpha = 0.90f),
                                    style = Stroke(
                                        width = 2.0.dp.toPx() * invZoom,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }
                            if (stage2T > 0.78f) {
                                val headT = ((stage2T - 0.78f) / 0.22f).coerceIn(0f, 1f)
                                val headLen = 6.5.dp.toPx() * invZoom * headT
                                val angle = cue.tipAngleRad
                                val wing1 = Offset(
                                    x = cue.tipPos.x - headLen * cos(angle - 0.52f),
                                    y = cue.tipPos.y - headLen * sin(angle - 0.52f),
                                )
                                val wing2 = Offset(
                                    x = cue.tipPos.x - headLen * cos(angle + 0.52f),
                                    y = cue.tipPos.y - headLen * sin(angle + 0.52f),
                                )
                                val strokeW = 2.0.dp.toPx() * invZoom
                                drawLine(
                                    color = cue.accent.copy(alpha = 0.92f),
                                    start = cue.tipPos,
                                    end = wing1,
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    color = cue.accent.copy(alpha = 0.92f),
                                    start = cue.tipPos,
                                    end = wing2,
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        // Stage 3 (0.40..0.78): Callout label pill + Devanagari-safe clipRect reveal
                        val layout = cue.labelLayout
                        val stage3T = MarkerEasing.transform(((localFrac - 0.40f) / 0.38f).coerceIn(0f, 1f))
                        if (layout != null && stage3T > 0.01f) {
                            val padH = 8.dp.toPx()
                            val padV = 4.dp.toPx()
                            val pillW = layout.size.width + padH * 2f
                            val pillH = layout.size.height + padV * 2f
                            val pivotX = cue.tipPos.x
                            val pivotY = cue.tipPos.y
                            // Keep callout pill legible at constant screen size while anchored pixel-perfectly to tip,
                            // and clamp inside the container bounds so edge anchors never clip off-screen.
                            scale(scaleX = invZoom, scaleY = invZoom, pivot = Offset(pivotX, pivotY)) {
                                val rawLeft = if (cue.flipLeft) pivotX - pillW - 5.dp.toPx() else pivotX + 5.dp.toPx()
                                val rawTop = pivotY - pillH * 0.5f
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                val uMin = cx - (cx + activePose.tx) * invZoom
                                val uMax = cx + (size.width - cx - activePose.tx) * invZoom
                                val vMin = cy - (cy + activePose.ty) * invZoom
                                val vMax = cy + (size.height - cy - activePose.ty) * invZoom
                                val visLeft = pivotX + (uMin - pivotX) * activeZoom
                                val visRight = pivotX + (uMax - pivotX) * activeZoom
                                val visTop = pivotY + (vMin - pivotY) * activeZoom
                                val visBottom = pivotY + (vMax - pivotY) * activeZoom
                                val margin = 4.dp.toPx()
                                val boxLeft = rawLeft.coerceIn(
                                    visLeft + margin,
                                    (visRight - pillW - margin).coerceAtLeast(visLeft + margin),
                                )
                                val boxTop = rawTop.coerceIn(
                                    visTop + margin,
                                    (visBottom - pillH - margin).coerceAtLeast(visTop + margin),
                                )
                                drawRoundRect(
                                    color = Color(0xFFFFFEFA).copy(alpha = 0.94f * stage3T),
                                    topLeft = Offset(boxLeft, boxTop),
                                    size = Size(pillW, pillH),
                                    cornerRadius = CornerRadius(6.dp.toPx()),
                                )
                                drawRoundRect(
                                    color = cue.accent.copy(alpha = 0.65f * stage3T),
                                    topLeft = Offset(boxLeft, boxTop),
                                    size = Size(pillW, pillH),
                                    cornerRadius = CornerRadius(6.dp.toPx()),
                                    style = Stroke(width = 1.3.dp.toPx()),
                                )
                                translate(left = boxLeft + padH, top = boxTop + padV) {
                                    drawRevealTextLayout(
                                        layout = layout,
                                        progress = stage3T,
                                        topBleedPx = 8.dp.toPx(),
                                        bottomBleedPx = 10.dp.toPx(),
                                        penDotColor = cue.accent,
                                        showPenDot = isActiveStep && isPlaying,
                                        clipWidthPx = layout.size.width.toFloat(),
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle Reset View chip shown only when user manually pinched/panned
                androidx.compose.animation.AnimatedVisibility(
                    visible = manualMode && showResetChip,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                ) {
                    Surface(
                        onClick = {
                            manualMode = false
                            manualScale = 1f
                            manualTx = 0f
                            manualTy = 0f
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFFFFEFA).copy(alpha = 0.94f),
                        shadowElevation = 2.dp,
                        modifier = Modifier.border(
                            1.dp,
                            Color(0xFF2F5D8C).copy(alpha = 0.45f),
                            RoundedCornerShape(999.dp),
                        ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.ZoomReset,
                                contentDescription = "Reset View",
                                tint = Color(0xFF2F5D8C),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Reset View",
                                fontFamily = UiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = Color(0xFF2D2D2D),
                            )
                        }
                    }
                }
            }
        }

        if (!block.caption.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = block.caption,
                fontFamily = BoardFontFamily,
                fontSize = 12.5.sp,
                color = palette.inkSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
