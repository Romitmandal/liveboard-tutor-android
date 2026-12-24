package com.romit.liveboardtutor.ui.components

import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.romit.liveboardtutor.data.BoardElement
import com.romit.liveboardtutor.data.ElementPacing
import com.romit.liveboardtutor.data.ElementTiming
import com.romit.liveboardtutor.data.ElementType
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.LessonStep
import com.romit.liveboardtutor.player.PlaybackClockAnchor
import com.romit.liveboardtutor.ui.AppIcons
import com.romit.liveboardtutor.ui.canvas.ElementRenderContext
import com.romit.liveboardtutor.ui.canvas.ElementRendererRegistry
import com.romit.liveboardtutor.ui.canvas.ReusablePathDrawer
import com.romit.liveboardtutor.ui.canvas.SketchPathCache
import com.romit.liveboardtutor.ui.theme.LocalBoardPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private object BoardBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(8)

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
    fun clear() {
        cache.evictAll()
    }
}

private const val PREVIOUS_STEP_DIM_ALPHA = 0.44f

@Composable
fun WhiteboardCanvas(
    lessonId: String?,
    previousElements: List<BoardElement>,
    step: LessonStep?,
    stepProgress: Float,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isDwelling: Boolean,
    clockRevision: Int,
    clockProvider: () -> PlaybackClockAnchor,
    diagramsFolderUri: String?,
    repository: LessonRepository,
    fullScreen: Boolean = false,
    controlsVisible: Boolean = true,
    resetViewTrigger: Int = 0,
    onTransformedChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalBoardPalette.current
    val localDensity = LocalDensity.current
    val textMeasurer = rememberTextMeasurer(cacheSize = 32)

    val pathCache = remember { SketchPathCache(maxEntries = 128) }
    val pathDrawer = remember { ReusablePathDrawer() }
    val colorCache = remember(palette) { HashMap<String, Color>(16) }

    DisposableEffect(lessonId) {
        onDispose {
            pathCache.clear()
        }
    }

    var scale by remember(lessonId) { mutableFloatStateOf(1f) }
    var pan by remember(lessonId) { mutableStateOf(Offset.Zero) }
    var boardWidthPx by remember { mutableIntStateOf(0) }
    var boardHeightPx by remember { mutableIntStateOf(0) }

    // Draw-phase-only master clock state: updated via withFrameNanos, read ONLY inside Canvas {}
    // so continuous stroke animation causes ZERO Compose recompositions.
    val renderPositionMs = remember { mutableLongStateOf(currentPositionMs) }

    // Sync draw-phase position on discrete state updates without restarting the vsync loop every poll
    LaunchedEffect(currentPositionMs, isPlaying, isDwelling) {
        if (!isPlaying || isDwelling) {
            renderPositionMs.longValue = if (isDwelling) {
                durationMs.coerceAtLeast(0L)
            } else {
                currentPositionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
            }
        }
    }

    LaunchedEffect(isPlaying, isDwelling, clockRevision) {
        renderPositionMs.longValue = if (isDwelling) {
            durationMs.coerceAtLeast(0L)
        } else {
            clockProvider().sampleAtNanos(System.nanoTime())
        }
        if (!isPlaying || isDwelling) return@LaunchedEffect

        while (true) {
            withFrameNanos {
                val anchor = clockProvider()
                renderPositionMs.longValue = anchor.sampleAtNanos(System.nanoTime())
            }
        }
    }

    // Precompute hybrid pen-speed timings whenever step, duration, or board size changes
    // (zero regex/word-matching allocations inside the frame draw loop!)
    val boardWidthDp = with(localDensity) { boardWidthPx.toDp().value }.coerceAtLeast(280f)
    val boardHeightDp = with(localDensity) { boardHeightPx.toDp().value }.coerceAtLeast(220f)
    val widthKeyDp = (boardWidthDp / 8f).roundToInt() * 8
    val heightKeyDp = (boardHeightDp / 8f).roundToInt() * 8

    val elementTimings: Map<String, ElementTiming> = remember(step, durationMs, widthKeyDp, heightKeyDp) {
        if (step == null || step.elements.isEmpty()) {
            emptyMap()
        } else {
            val map = HashMap<String, ElementTiming>(step.elements.size)
            for (el in step.elements) {
                map[el.id] = ElementPacing.resolveTiming(
                    element = el,
                    step = step,
                    stepDurationMs = durationMs,
                    boardWidthDp = boardWidthDp,
                    boardHeightDp = boardHeightDp,
                )
            }
            map
        }
    }

    val mediaRevision by repository.mediaRevision.collectAsStateWithLifecycle()
    val loadedImages = remember(lessonId, diagramsFolderUri) { mutableStateMapOf<String, ImageBitmap>() }
    val imagePaths = remember(previousElements, step?.elements) {
        (previousElements + step?.elements.orEmpty())
            .filter { it.type == ElementType.IMAGE && !it.imagePath.isNullOrBlank() }
            .map { it.id to it.imagePath!! }
    }
    LaunchedEffect(mediaRevision) {
        if (mediaRevision > 0) {
            BoardBitmapCache.clear()
        }
    }
    LaunchedEffect(lessonId, imagePaths, diagramsFolderUri, mediaRevision) {
        if (lessonId.isNullOrBlank() || imagePaths.isEmpty()) return@LaunchedEffect
        for ((elId, path) in imagePaths) {
            val cacheKey = "$lessonId|${diagramsFolderUri.orEmpty()}|$mediaRevision|$path"
            val cached = BoardBitmapCache.get(cacheKey)
            if (cached != null) {
                loadedImages[elId] = cached
                continue
            }
            val decoded = withContext(Dispatchers.IO) {
                repository.loadImageBitmap(lessonId, path, diagramsFolderUri, maxDim = 1024)
            }
            if (decoded != null) {
                BoardBitmapCache.put(cacheKey, decoded)
                loadedImages[elId] = decoded
            }
        }
    }

    val dotColor = palette.dotGrid.copy(alpha = if (palette.isDark) 0.85f else 0.78f)
    val isTransformed = scale > 1.04f || abs(pan.x) > 4f || abs(pan.y) > 4f
    val shape = RoundedCornerShape(if (fullScreen) 0.dp else 14.dp)
    val borderModifier = if (fullScreen) Modifier else Modifier.border(1.dp, palette.divider, shape)

    LaunchedEffect(isTransformed) {
        onTransformedChanged?.invoke(isTransformed)
    }
    DisposableEffect(Unit) {
        onDispose {
            onTransformedChanged?.invoke(false)
        }
    }
    LaunchedEffect(resetViewTrigger) {
        if (resetViewTrigger > 0 && isTransformed) {
            scale = 1f
            pan = Offset.Zero
        }
    }

    val tapResetModifier = if (fullScreen) {
        Modifier
    } else {
        Modifier.pointerInput(lessonId) {
            detectTapGestures(
                onDoubleTap = {
                    scale = 1f
                    pan = Offset.Zero
                }
            )
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.canvasBackground)
            .then(borderModifier)
            .onSizeChanged { sz ->
                boardWidthPx = sz.width
                boardHeightPx = sz.height
            }
            .then(tapResetModifier)
            .pointerInput(lessonId) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    val newScale = (scale * zoomChange).coerceIn(1f, 3.5f)
                    if (newScale <= 1.01f) {
                        scale = 1f
                        pan = Offset.Zero
                    } else {
                        val maxPanX = size.width * (newScale - 1f) * 0.55f
                        val maxPanY = size.height * (newScale - 1f) * 0.55f
                        scale = newScale
                        pan = Offset(
                            x = (pan.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                            y = (pan.y + panChange.y).coerceIn(-maxPanY, maxPanY),
                        )
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawDotGrid(dotColor, stepPx = 24.dp.toPx(), radiusPx = 1.05.dp.toPx())

            if (previousElements.isEmpty() && (step == null || step.elements.isEmpty())) return@Canvas

            val padX = (size.width * 0.035f).coerceIn(10f, 24f)
            val padY = (size.height * 0.04f).coerceIn(10f, 24f)
            val innerW = (size.width - padX * 2f).coerceAtLeast(1f)
            val innerH = (size.height - padY * 2f).coerceAtLeast(1f)
            val innerWidthDp = innerW / density.coerceAtLeast(1f)

            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val framePosMs = renderPositionMs.longValue
            val stepFinished = isDwelling || (durationMs > 0L && framePosMs >= durationMs)

            // Apply pan/zoom as a GPU canvas transform so SketchPathCache stays 100% hot
            withTransform({
                translate(left = center.x + pan.x, top = center.y + pan.y)
                scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                translate(left = -center.x, top = -center.y)
            }) {
                // 1) Completed elements from previous steps (cleanly dimmed once at 0.44 alpha)
                for (el in previousElements) {
                    val renderer = ElementRendererRegistry.rendererFor(el.type)
                    val ctx = ElementRenderContext(
                        boardW = innerW,
                        boardH = innerH,
                        boardWidthDp = innerWidthDp,
                        padX = padX,
                        padY = padY,
                        palette = palette,
                        textMeasurer = textMeasurer,
                        pathCache = pathCache,
                        pathDrawer = pathDrawer,
                        dimFactor = PREVIOUS_STEP_DIM_ALPHA,
                        drawPenTip = false,
                        loadedImage = loadedImages[el.id],
                        colorCache = colorCache,
                    )
                    with(renderer) {
                        render(el, ElementPacing.COMPLETED_STAGE, ctx)
                    }
                }

                // 2) Active step elements driven deterministically by master clock + hybrid pen-speed pacing
                if (step != null) {
                    for (el in step.elements) {
                        val timing = elementTimings[el.id] ?: continue
                        val visible = stepFinished || (framePosMs >= timing.startMs && (isPlaying || framePosMs > 0L))
                        if (!visible) continue

                        val stage = ElementPacing.computeStageProgress(
                            element = el,
                            timing = timing,
                            currentPositionMs = framePosMs,
                            stepCompleted = stepFinished,
                        )
                        val animatingNow = isPlaying && !stepFinished &&
                            ElementPacing.isAnimating(stage, !el.text.isNullOrBlank(), el.type)

                        val renderer = ElementRendererRegistry.rendererFor(el.type)
                        val ctx = ElementRenderContext(
                            boardW = innerW,
                            boardH = innerH,
                            boardWidthDp = innerWidthDp,
                            padX = padX,
                            padY = padY,
                            palette = palette,
                            textMeasurer = textMeasurer,
                            pathCache = pathCache,
                            pathDrawer = pathDrawer,
                            dimFactor = 1f,
                            drawPenTip = animatingNow,
                            loadedImage = loadedImages[el.id],
                            colorCache = colorCache,
                        )
                        with(renderer) {
                            render(el, stage, ctx)
                        }
                    }
                }
            }
        }

        // Empty / ready states
        if (previousElements.isEmpty() && (step == null || step.elements.isEmpty())) {
            Text(
                text = "Waiting for lesson payload on POST /draw",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )
        } else if (step != null && stepProgress <= 0f && !isPlaying && previousElements.isEmpty()) {
            Surface(
                color = palette.surfaceElevated.copy(alpha = 0.94f),
                shape = RoundedCornerShape(999.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .border(1.dp, palette.divider, RoundedCornerShape(999.dp)),
            ) {
                Text(
                    text = "Tap Play to animate ${step.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // Explicit "Reset View" button when zoomed or panned (hidden in Full-Screen when floating pill already shows it)
        AnimatedVisibility(
            visible = isTransformed && (!fullScreen || !controlsVisible),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .then(if (fullScreen) Modifier.statusBarsPadding().displayCutoutPadding() else Modifier)
                .padding(8.dp),
        ) {
            Surface(
                onClick = {
                    scale = 1f
                    pan = Offset.Zero
                },
                shape = RoundedCornerShape(999.dp),
                color = palette.surfaceElevated.copy(alpha = 0.96f),
                shadowElevation = 1.dp,
                modifier = Modifier.border(1.dp, palette.divider, RoundedCornerShape(999.dp)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.ZoomReset,
                        contentDescription = "Reset View",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Reset View · ${((scale * 10f).roundToInt() / 10f)}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMain,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDotGrid(color: Color, stepPx: Float, radiusPx: Float) {
    var x = stepPx * 0.5f
    while (x < size.width) {
        var y = stepPx * 0.5f
        while (y < size.height) {
            drawCircle(color = color, radius = radiusPx, center = Offset(x, y))
            y += stepPx
        }
        x += stepPx
    }
}
