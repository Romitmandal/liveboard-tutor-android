package com.romit.liveboardtutor.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.romit.liveboardtutor.data.BlockTiming
import com.romit.liveboardtutor.data.BlockType
import com.romit.liveboardtutor.data.DiagramAnchorStore
import com.romit.liveboardtutor.data.ElementPacing
import com.romit.liveboardtutor.data.Lesson
import com.romit.liveboardtutor.data.LessonParser
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.LessonStep
import com.romit.liveboardtutor.data.NotebookBlock
import com.romit.liveboardtutor.data.collectNotebookStepSlice
import com.romit.liveboardtutor.data.formatDoubtMarkerLabel
import com.romit.liveboardtutor.data.resolveStepBlocksForNotebook
import com.romit.liveboardtutor.player.PlaybackClockAnchor
import com.romit.liveboardtutor.ui.AppIcons
import com.romit.liveboardtutor.ui.canvas.ReusablePathDrawer
import com.romit.liveboardtutor.ui.theme.BoardFontFamily
import com.romit.liveboardtutor.ui.theme.BoardPalette
import com.romit.liveboardtutor.ui.theme.LocalBoardPalette
import com.romit.liveboardtutor.ui.theme.UiFontFamily
import com.romit.liveboardtutor.ui.theme.harmonizeElementColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

private object NotebookBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(10)

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
    fun clear() {
        cache.evictAll()
    }
}

private data class NotebookEntry(
    val key: String,
    val stepIndex: Int,
    val stepId: String,
    val stepLabel: String,
    val isActiveStep: Boolean,
    val isStepDoubt: Boolean,
    val showDoubtChip: Boolean,
    val showStepDivider: Boolean,
    val block: NotebookBlock,
)

private const val PREVIOUS_STEP_NOTEBOOK_ALPHA = 0.82f
private const val GRAIN_TILE_SIZE = 128

/**
 * Generates a single lightweight deterministic paper-grain texture tile cached in memory.
 * Never redrawn or allocated per frame.
 */
private fun buildPaperGrainBrush(tint: Color, isDark: Boolean): ShaderBrush {
    val bmp = Bitmap.createBitmap(GRAIN_TILE_SIZE, GRAIN_TILE_SIZE, Bitmap.Config.ARGB_8888)
    val baseRgb = tint.toArgb() and 0x00FFFFFF
    val pixels = IntArray(GRAIN_TILE_SIZE * GRAIN_TILE_SIZE)
    var seed = if (isDark) 0x5A3C9E21L else 0x1F4B7D93L
    for (i in pixels.indices) {
        seed = (seed * 6364136223846793005L + 1442695040888963407L)
        val r = ((seed ushr 32) and 0xFFL).toInt()
        if (r < 42) {
            val alpha = if (isDark) (r % 8) + 4 else (r % 9) + 5
            pixels[i] = (alpha shl 24) or baseRgb
        } else {
            pixels[i] = 0
        }
    }
    bmp.setPixels(pixels, 0, GRAIN_TILE_SIZE, 0, 0, GRAIN_TILE_SIZE, GRAIN_TILE_SIZE)
    val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    return ShaderBrush(shader)
}

@Composable
fun NotebookPageView(
    lesson: Lesson?,
    currentStepIndex: Int,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isDwelling: Boolean,
    clockRevision: Int,
    clockProvider: () -> PlaybackClockAnchor,
    diagramsFolderUri: String?,
    repository: LessonRepository,
    anchorStore: DiagramAnchorStore,
    compactMode: Boolean,
    fullScreen: Boolean = false,
    controlsVisible: Boolean = true,
    resetViewTrigger: Int = 0,
    onAnyDiagramManualZoomChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalBoardPalette.current
    val lessonId = lesson?.lessonId
    val textMeasurer = rememberTextMeasurer(cacheSize = 32)
    val localDensity = LocalDensity.current
    val listState = rememberLazyListState()
    val zoomedDiagramIds = remember { mutableStateMapOf<String, Boolean>() }

    DisposableEffect(Unit) {
        onDispose {
            zoomedDiagramIds.clear()
            onAnyDiagramManualZoomChanged?.invoke(false)
        }
    }

    val handleDiagramZoomChanged: (String, Boolean) -> Unit = remember(onAnyDiagramManualZoomChanged) {
        { id, zoomed ->
            if (zoomed) {
                zoomedDiagramIds[id] = true
            } else {
                zoomedDiagramIds.remove(id)
            }
            onAnyDiagramManualZoomChanged?.invoke(zoomedDiagramIds.isNotEmpty())
        }
    }

    // Reset scroll strictly when switching lessons — NEVER on theme switch!
    var lastLessonId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(lessonId) {
        if (lastLessonId != null && lastLessonId != lessonId) {
            listState.scrollToItem(0)
        }
        lastLessonId = lessonId
    }

    // Cached static grain tile per theme mode
    val grainBrush = remember(palette.isDark, palette.notebookGrainTint) {
        buildPaperGrainBrush(palette.notebookGrainTint, palette.isDark)
    }

    // Draw-phase-only master clock smoothing (identical contract to WhiteboardCanvas)
    val renderPositionMs = remember { mutableLongStateOf(currentPositionMs) }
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
                renderPositionMs.longValue = clockProvider().sampleAtNanos(System.nanoTime())
            }
        }
    }

    // Flatten visible notebook steps up to currentStepIndex (respecting clearPrevious)
    val stepSlice: List<Pair<Int, LessonStep>> = remember(lesson, currentStepIndex) {
        val steps = lesson?.steps.orEmpty()
        collectNotebookStepSlice(steps, currentStepIndex)
    }
    val entries: List<NotebookEntry> = remember(stepSlice, currentStepIndex) {
        val list = ArrayList<NotebookEntry>()
        stepSlice.forEachIndexed { sliceIdx, (stepIdx, step) ->
            val blocks = resolveStepBlocksForNotebook(step)
            val isActive = stepIdx == currentStepIndex
            blocks.forEachIndexed { blockIdx, block ->
                list.add(
                    NotebookEntry(
                        key = "${step.id}__${block.id}__${stepIdx}_$blockIdx",
                        stepIndex = stepIdx,
                        stepId = step.id,
                        stepLabel = step.label,
                        isActiveStep = isActive,
                        isStepDoubt = step.isDoubt,
                        showDoubtChip = step.isDoubt && blockIdx == 0,
                        showStepDivider = sliceIdx > 0 && blockIdx == 0,
                        block = block,
                    )
                )
            }
        }
        list
    }

    // Precompute active step block timings whenever step or duration changes (zero per-frame regex!)
    val activeStep = lesson?.steps?.getOrNull(currentStepIndex)
    val activeBlocks = remember(activeStep) {
        activeStep?.let { resolveStepBlocksForNotebook(it) }.orEmpty()
    }
    val activeTimings: Map<String, BlockTiming> = remember(activeStep, activeBlocks, durationMs) {
        if (activeStep == null || activeBlocks.isEmpty()) {
            emptyMap()
        } else {
            ElementPacing.resolveStepBlockTimings(activeBlocks, activeStep, durationMs)
        }
    }

    // Determine currently active block index strictly from discrete position polls (not per frame!)
    val activeEntryIndex: Int = remember(entries, activeTimings, currentPositionMs, durationMs, isDwelling, currentStepIndex) {
        if (entries.isEmpty()) return@remember -1
        val activeIndices = entries.withIndex().filter { it.value.isActiveStep }
        if (activeIndices.isEmpty()) return@remember entries.lastIndex
        if (isDwelling || (durationMs > 0L && currentPositionMs >= durationMs)) {
            return@remember activeIndices.last().index
        }
        var latestStarted = activeIndices.first().index
        for (indexed in activeIndices) {
            val timing = activeTimings[indexed.value.block.id] ?: continue
            if (currentPositionMs >= timing.startMs) {
                latestStarted = indexed.index
            }
        }
        latestStarted
    }

    // Preload diagrams asynchronously with LRU caching (invalidated when /upload overwrites images)
    val mediaRevision by repository.mediaRevision.collectAsStateWithLifecycle()
    val loadedImages = remember(lessonId, diagramsFolderUri) { mutableStateMapOf<String, ImageBitmap>() }
    val diagramPaths = remember(entries) {
        entries.mapNotNull { entry ->
            if (entry.block.type == BlockType.DIAGRAM) entry.block.imagePath?.takeIf { it.isNotBlank() }
            else null
        }.distinct()
    }
    LaunchedEffect(mediaRevision) {
        if (mediaRevision > 0) {
            NotebookBitmapCache.clear()
        }
    }
    LaunchedEffect(lessonId, diagramPaths, diagramsFolderUri, mediaRevision) {
        if (lessonId.isNullOrBlank() || diagramPaths.isEmpty()) return@LaunchedEffect
        for (imgRef in diagramPaths) {
            val cacheKey = "$lessonId|${diagramsFolderUri.orEmpty()}|$mediaRevision|$imgRef"
            val cached = NotebookBitmapCache.get(cacheKey)
            if (cached != null) {
                loadedImages[imgRef] = cached
                continue
            }
            val decoded = withContext(Dispatchers.IO) {
                repository.loadImageBitmap(lessonId, imgRef, diagramsFolderUri, maxDim = 1024)
            }
            if (decoded != null) {
                NotebookBitmapCache.put(cacheKey, decoded)
                loadedImages[imgRef] = decoded
            }
        }
    }

    // Auto-follow & manual scroll detection
    var isAutoFollow by remember(lessonId) { mutableStateOf(true) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var followTrigger by remember { mutableIntStateOf(0) }
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    val currentIsDragging by rememberUpdatedState(isUserDragging)
    val currentIsProgrammatic by rememberUpdatedState(isProgrammaticScroll)

    LaunchedEffect(isUserDragging) {
        if (isUserDragging) {
            isAutoFollow = false
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { inProgress ->
                if (inProgress && currentIsDragging && !currentIsProgrammatic) {
                    isAutoFollow = false
                }
            }
    }

    LaunchedEffect(activeEntryIndex, currentStepIndex, isAutoFollow, followTrigger) {
        if (!isAutoFollow || activeEntryIndex < 0 || activeEntryIndex >= entries.size) return@LaunchedEffect
        val forced = followTrigger > 0
        if (forced) followTrigger = 0
        // Smoothly keep the active block around ~42–60% down the viewport
        isProgrammaticScroll = true
        try {
            val layoutInfo = listState.layoutInfo
            val viewportH = layoutInfo.viewportSize.height
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeEntryIndex }
            if (viewportH <= 0) {
                listState.animateScrollToItem(activeEntryIndex, 0)
            } else if (visibleItem != null) {
                val desiredTop = (viewportH * 0.42f).toInt()
                val comfortablyVisible = visibleItem.offset in (viewportH * 0.08f).toInt()..(viewportH * 0.62f).toInt()
                if (!comfortablyVisible || forced) {
                    val delta = (visibleItem.offset - desiredTop).toFloat()
                    if (abs(delta) > 20f) {
                        listState.animateScrollBy(delta)
                    }
                }
            } else {
                listState.animateScrollToItem(activeEntryIndex, 0)
                withFrameNanos { }
                val settled = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeEntryIndex }
                if (settled != null) {
                    val desiredTop = (listState.layoutInfo.viewportSize.height * 0.40f).toInt()
                    val delta = (settled.offset - desiredTop).toFloat()
                    if (abs(delta) > 20f) {
                        listState.animateScrollBy(delta)
                    }
                }
            }
        } finally {
            isProgrammaticScroll = false
        }
    }

    // Notebook geometry (responsive to narrow split-screen)
    val marginLineDp: Dp = if (compactMode) 18.dp else 28.dp
    val contentStartDp: Dp = if (compactMode) 28.dp else 40.dp
    val contentEndDp: Dp = if (compactMode) 12.dp else 18.dp
    val ruleStepPx = with(localDensity) { (if (compactMode) 26.dp else 28.dp).toPx() }
    val marginLinePx = with(localDensity) { marginLineDp.toPx() }
    val ruleStrokePx = with(localDensity) { 1.dp.toPx() }
    val marginStrokePx = with(localDensity) { 1.25.dp.toPx() }
    val shape = RoundedCornerShape(if (fullScreen) 0.dp else 14.dp)
    val borderModifier = if (fullScreen) Modifier else Modifier.border(1.dp, palette.divider, shape)
    val itemSpacingDp: Dp = if (compactMode) 10.dp else 13.dp
    val itemSpacingPx = with(localDensity) { itemSpacingDp.toPx() }
    val measuredItemHeights = remember(lessonId, compactMode) { HashMap<Int, Int>() }
    val navBottomInset = if (fullScreen) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.canvasBackground)
            .then(borderModifier)
            .drawBehind {
                // 1) Static cached subtle paper grain tile (zero per-frame bitmap alloc)
                drawRect(brush = grainBrush)

                // 2) Faint horizontal ruled lines synced continuously across item boundaries (draw-phase only)
                val layoutInfo = listState.layoutInfo
                for (info in layoutInfo.visibleItemsInfo) {
                    measuredItemHeights[info.index] = info.size
                }
                var totalScrollPx = listState.firstVisibleItemScrollOffset.toFloat()
                val firstIdx = listState.firstVisibleItemIndex
                for (i in 0 until firstIdx) {
                    val h = measuredItemHeights[i] ?: continue
                    totalScrollPx += h + itemSpacingPx
                }
                val startY = ((ruleStepPx - (totalScrollPx % ruleStepPx)) % ruleStepPx)
                var y = startY
                while (y < size.height) {
                    drawLine(
                        color = palette.notebookRuleLine,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = ruleStrokePx,
                    )
                    y += ruleStepPx
                }

                // 3) Subtle vertical left margin line
                drawLine(
                    color = palette.notebookMarginLine,
                    start = Offset(marginLinePx, 0f),
                    end = Offset(marginLinePx, size.height),
                    strokeWidth = marginStrokePx,
                )
            },
    ) {
        if (entries.isEmpty()) {
            Text(
                text = "Waiting for notebook blocks on POST /draw",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = contentStartDp,
                    end = contentEndDp,
                    top = if (fullScreen) 20.dp else if (compactMode) 12.dp else 18.dp,
                    bottom = if (fullScreen) 180.dp + navBottomInset else 108.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(if (compactMode) 10.dp else 13.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(
                    items = entries,
                    key = { _, item -> item.key },
                ) { _, entry ->
                    val blockAlpha = if (entry.isActiveStep) 1f else PREVIOUS_STEP_NOTEBOOK_ALPHA
                    val blockTiming = if (entry.isActiveStep) activeTimings[entry.block.id] else null

                    val progressProvider: () -> Float = remember(entry.isActiveStep, blockTiming, durationMs, isDwelling) {
                        {
                            if (!entry.isActiveStep || isDwelling) {
                                1f
                            } else if (blockTiming == null) {
                                1f
                            } else {
                                val pos = renderPositionMs.longValue
                                val stepDone = durationMs > 0L && pos >= durationMs
                                ElementPacing.computeWindowProgress(
                                    startMs = blockTiming.startMs,
                                    durationMs = blockTiming.durationMs,
                                    positionMs = pos,
                                    stepCompleted = stepDone,
                                )
                            }
                        }
                    }

                    val itemProgressProvider: (Int) -> Float = remember(entry.isActiveStep, blockTiming, durationMs, isDwelling) {
                        { itemIdx ->
                            if (!entry.isActiveStep || isDwelling || blockTiming == null) {
                                1f
                            } else {
                                val t = blockTiming.itemTimings.getOrNull(itemIdx)
                                if (t == null) {
                                    progressProvider()
                                } else {
                                    val pos = renderPositionMs.longValue
                                    val stepDone = durationMs > 0L && pos >= durationMs
                                    ElementPacing.computeWindowProgress(
                                        startMs = t.startMs,
                                        durationMs = t.durationMs,
                                        positionMs = pos,
                                        stepCompleted = stepDone,
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = blockAlpha
                            },
                    ) {
                        if (entry.showStepDivider && !entry.showDoubtChip) {
                            Spacer(modifier = Modifier.height(if (compactMode) 4.dp else 8.dp))
                        }

                        if (entry.showDoubtChip) {
                            DoubtStepMarkerChip(
                                label = entry.stepLabel,
                                palette = palette,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }

                        NotebookBlockRenderer(
                            block = entry.block,
                            palette = palette,
                            compactMode = compactMode,
                            textMeasurer = textMeasurer,
                            isActiveStep = entry.isActiveStep,
                            isPlaying = isPlaying && !isDwelling,
                            isDwelling = isDwelling,
                            step = if (entry.isActiveStep) activeStep else null,
                            blockTiming = blockTiming,
                            durationMs = durationMs,
                            anchorStore = anchorStore,
                            renderPositionMsProvider = { renderPositionMs.longValue },
                            progressProvider = progressProvider,
                            itemProgressProvider = itemProgressProvider,
                            loadedImage = entry.block.imagePath?.let { loadedImages[it] },
                            showDiagramResetChip = !fullScreen || !controlsVisible,
                            resetViewTrigger = resetViewTrigger,
                            onDiagramManualZoomChanged = handleDiagramZoomChanged,
                        )
                    }
                }
            }
        }

        // Calm start prompt when the opening step is paused at 0ms (matches WhiteboardCanvas)
        AnimatedVisibility(
            visible = activeStep != null && currentStepIndex == 0 && currentPositionMs <= 0L && !isPlaying && !isDwelling && entries.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp),
        ) {
            Surface(
                color = palette.surfaceElevated.copy(alpha = 0.94f),
                shape = RoundedCornerShape(999.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.border(1.dp, palette.divider, RoundedCornerShape(999.dp)),
            ) {
                Text(
                    text = "Tap Play to write ${activeStep?.label.orEmpty()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // Translucent "Follow" chip appears when user manually scrolls away
        AnimatedVisibility(
            visible = !isAutoFollow && entries.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(if (fullScreen) Modifier.navigationBarsPadding() else Modifier)
                .padding(end = 12.dp, bottom = if (fullScreen) 140.dp else 12.dp),
        ) {
            Surface(
                onClick = {
                    isAutoFollow = true
                    followTrigger++
                },
                shape = RoundedCornerShape(999.dp),
                color = palette.surfaceElevated.copy(alpha = 0.92f),
                shadowElevation = 2.dp,
                modifier = Modifier.border(1.dp, palette.accentBlue.copy(alpha = 0.55f), RoundedCornerShape(999.dp)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.ChevronDown,
                        contentDescription = "Resume auto-follow",
                        tint = palette.accentBlue,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Follow",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMain,
                    )
                }
            }
        }
    }
}

@Composable
private fun DoubtStepMarkerChip(
    label: String,
    palette: BoardPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            color = palette.doubtChipBg,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.border(1.dp, palette.doubtChipBorder, RoundedCornerShape(999.dp)),
        ) {
            Text(
                text = formatDoubtMarkerLabel(label),
                fontFamily = UiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = palette.warningTerracotta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(palette.doubtChipBorder.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun NotebookBlockRenderer(
    block: NotebookBlock,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    isDwelling: Boolean,
    step: LessonStep?,
    blockTiming: BlockTiming?,
    durationMs: Long,
    anchorStore: DiagramAnchorStore,
    renderPositionMsProvider: () -> Long,
    progressProvider: () -> Float,
    itemProgressProvider: (Int) -> Float,
    loadedImage: ImageBitmap?,
    showDiagramResetChip: Boolean = true,
    resetViewTrigger: Int = 0,
    onDiagramManualZoomChanged: ((String, Boolean) -> Unit)? = null,
) {
    val accent = remember(block.colorHex, palette) {
        if (!block.colorHex.isNullOrBlank()) {
            harmonizeElementColor(LessonParser.parseColor(block.colorHex, palette.accentBlue), palette)
        } else {
            palette.accentBlue
        }
    }

    when (block.type) {
        BlockType.HEADING -> HeadingBlock(
            text = block.text,
            accent = accent,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )

        BlockType.SUBHEADING -> SubheadingBlock(
            text = block.text,
            accent = accent,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )

        BlockType.PARAGRAPH -> DevanagariRevealText(
            text = block.text,
            style = remember(palette.inkMain, compactMode) {
                TextStyle(
                    fontFamily = UiFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = if (compactMode) 13.5.sp else 14.5.sp,
                    lineHeight = if (compactMode) 20.5.sp else 22.sp,
                    color = palette.inkMain,
                    platformStyle = PlatformTextStyle(includeFontPadding = true),
                )
            },
            textMeasurer = textMeasurer,
            progressProvider = progressProvider,
            penDotColor = accent,
            showPenDot = isActiveStep && isPlaying,
            emphasis = block.emphasis,
            emphasisWashColor = palette.highlighter,
            emphasisUnderlineColor = accent,
            emphasisAlpha = if (palette.isDark) 0.22f else 0.28f,
            modifier = Modifier.fillMaxWidth(),
        )

        BlockType.BULLET_LIST -> BulletListBlock(
            block = block,
            accent = if (block.colorHex.isNullOrBlank()) palette.notebookBullet else accent,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            itemProgressProvider = itemProgressProvider,
        )

        BlockType.DEFINITION -> DefinitionBlock(
            term = block.term.orEmpty(),
            explanation = block.text,
            accent = if (block.colorHex.isNullOrBlank()) palette.successGreen else accent,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            emphasis = block.emphasis,
            progressProvider = progressProvider,
        )

        BlockType.HIGHLIGHT_NOTE -> HighlightNoteBlock(
            text = block.text,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )

        BlockType.EXAM_POINT -> ExamPointBlock(
            badge = block.term?.takeIf { it.isNotBlank() } ?: "Board Exam Key Point",
            text = block.text,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )

        BlockType.DIAGRAM -> InteractiveDiagramBlock(
            block = block,
            palette = palette,
            loadedImage = loadedImage,
            anchorStore = anchorStore,
            step = step,
            blockTiming = blockTiming,
            durationMs = durationMs,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            isDwelling = isDwelling,
            renderPositionMsProvider = renderPositionMsProvider,
            progressProvider = progressProvider,
            textMeasurer = textMeasurer,
            showResetChip = showDiagramResetChip,
            resetViewTrigger = resetViewTrigger,
            onManualZoomChanged = onDiagramManualZoomChanged,
        )

        BlockType.TABLE -> TableBlock(
            block = block,
            accent = accent,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )

        BlockType.VERSUS -> VersusBlock(
            block = block,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )

        BlockType.MINDMAP -> MindMapBlock(
            block = block,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )

        BlockType.BRACE -> BraceBlock(
            block = block,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )

        BlockType.DOODLE -> DoodleBlock(
            block = block,
            accent = if (block.colorHex.isNullOrBlank()) palette.accentBlue else accent,
            palette = palette,
            compactMode = compactMode,
            textMeasurer = textMeasurer,
            isActiveStep = isActiveStep,
            isPlaying = isPlaying,
            progressProvider = progressProvider,
        )
    }
}

@Composable
private fun HeadingBlock(
    text: String,
    accent: Color,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val style = remember(palette.inkMain, compactMode) {
        TextStyle(
            fontFamily = BoardFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compactMode) 20.5.sp else 23.sp,
            lineHeight = if (compactMode) 30.sp else 34.sp,
            color = palette.inkMain,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
        DevanagariRevealText(
            text = text,
            style = style,
            textMeasurer = textMeasurer,
            progressProvider = { (progressProvider() / 0.78f).coerceIn(0f, 1f) },
            penDotColor = accent,
            showPenDot = isActiveStep && isPlaying,
            modifier = Modifier.fillMaxWidth(),
        )
        // Animated left-to-right marker underline + small end dot (cached Path, zero per-frame alloc)
        val density = LocalDensity.current
        val pathDrawer = remember { ReusablePathDrawer() }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp),
        ) {
            val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(48f) }
            val heightPx = with(density) { 9.dp.toPx() }
            val waveAmpPx = with(density) { 1.1.dp.toPx() }
            val minMaxW = with(density) { 48.dp.toPx() }
            val maxW = (widthPx * 0.74f).coerceAtLeast(minMaxW).coerceAtMost(widthPx)
            val baseY = heightPx * 0.45f
            val underlinePath = remember(text, maxW, baseY, waveAmpPx) {
                Path().apply {
                    moveTo(0f, baseY)
                    val segs = 12
                    for (i in 1..segs) {
                        val f = i.toFloat() / segs.toFloat()
                        val x = maxW * f
                        val wave = sin(f * Math.PI * 2.5).toFloat() * waveAmpPx
                        lineTo(x, baseY + wave)
                    }
                }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val raw = progressProvider()
                val ulT = ((raw - 0.68f) / 0.32f).coerceIn(0f, 1f)
                if (ulT <= 0.01f) return@Canvas
                val seg = pathDrawer.measureSegment(underlinePath, ulT) ?: return@Canvas
                drawPath(
                    path = seg,
                    color = accent.copy(alpha = 0.85f),
                    style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                if (ulT > 0.90f) {
                    val dotAlpha = ((ulT - 0.90f) / 0.10f).coerceIn(0f, 1f)
                    drawCircle(
                        color = accent.copy(alpha = 0.95f * dotAlpha),
                        radius = 2.8.dp.toPx(),
                        center = Offset((maxW + 7.dp.toPx()).coerceAtMost(size.width - 3.dp.toPx()), baseY),
                    )
                }
            }
        }
    }
}

@Composable
private fun SubheadingBlock(
    text: String,
    accent: Color,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val style = remember(accent, palette.isDark, compactMode) {
        TextStyle(
            fontFamily = BoardFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compactMode) 16.5.sp else 18.sp,
            lineHeight = if (compactMode) 25.sp else 27.sp,
            color = accent,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Canvas(
            modifier = Modifier
                .padding(top = if (compactMode) 7.dp else 8.dp)
                .width(4.dp)
                .height(14.dp),
        ) {
            val t = (progressProvider() * 3f).coerceIn(0f, 1f)
            if (t <= 0.01f) return@Canvas
            drawRoundRect(
                color = accent.copy(alpha = 0.85f),
                topLeft = Offset.Zero,
                size = Size(size.width, size.height * t),
                cornerRadius = CornerRadius(size.width * 0.5f),
            )
        }
        DevanagariRevealText(
            text = text,
            style = style,
            textMeasurer = textMeasurer,
            progressProvider = progressProvider,
            penDotColor = accent,
            showPenDot = isActiveStep && isPlaying,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BulletListBlock(
    block: NotebookBlock,
    accent: Color,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    itemProgressProvider: (Int) -> Float,
) {
    val style = remember(palette.inkMain, compactMode) {
        TextStyle(
            fontFamily = UiFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (compactMode) 13.5.sp else 14.5.sp,
            lineHeight = if (compactMode) 20.5.sp else 22.sp,
            color = palette.inkMain,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(if (compactMode) 6.dp else 8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        block.items.forEachIndexed { idx, item ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Canvas(
                    modifier = Modifier
                        .padding(top = if (compactMode) 7.5.dp else 8.5.dp)
                        .size(7.dp),
                ) {
                    val t = itemProgressProvider(idx)
                    if (t <= 0.01f) return@Canvas
                    val scale = (t * 4f).coerceIn(0f, 1f)
                    drawCircle(
                        color = accent.copy(alpha = 0.90f * scale),
                        radius = (size.minDimension * 0.48f) * scale,
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                    )
                }
                DevanagariRevealText(
                    text = item.text,
                    style = style,
                    textMeasurer = textMeasurer,
                    progressProvider = { itemProgressProvider(idx) },
                    penDotColor = accent,
                    showPenDot = isActiveStep && isPlaying,
                    emphasis = item.emphasis ?: block.emphasis,
                    emphasisWashColor = palette.highlighter,
                    emphasisUnderlineColor = accent,
                    emphasisAlpha = if (palette.isDark) 0.22f else 0.28f,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DefinitionBlock(
    term: String,
    explanation: String,
    accent: Color,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    emphasis: List<String>?,
    progressProvider: () -> Float,
) {
    val termStyle = remember(accent, compactMode) {
        TextStyle(
            fontFamily = BoardFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compactMode) 15.5.sp else 16.5.sp,
            lineHeight = if (compactMode) 23.sp else 25.sp,
            color = accent,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    val bodyStyle = remember(palette.inkMain, compactMode) {
        TextStyle(
            fontFamily = UiFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (compactMode) 13.5.sp else 14.5.sp,
            lineHeight = if (compactMode) 20.5.sp else 22.sp,
            color = palette.inkMain,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        if (term.isNotBlank()) {
            val density = LocalDensity.current
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val maxW = constraints.maxWidth.coerceAtLeast(1)
                val layout = remember(term, termStyle, maxW, textMeasurer) {
                    textMeasurer.measure(
                        text = term,
                        style = termStyle,
                        constraints = Constraints(maxWidth = maxW),
                    )
                }
                val hDp = with(density) { layout.size.height.toDp() }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(hDp + 4.dp),
                ) {
                    val p = (progressProvider() / 0.35f).coerceIn(0f, 1f)
                    if (p <= 0.01f) return@Canvas
                    drawRevealTextLayout(
                        layout = layout,
                        progress = p,
                        topBleedPx = 8.dp.toPx(),
                        bottomBleedPx = 8.dp.toPx(),
                        penDotColor = accent,
                        showPenDot = isActiveStep && isPlaying,
                    )
                    if (layout.lineCount > 0) {
                        val lastIdx = layout.lineCount - 1
                        val ulEnd = (layout.getLineRight(lastIdx) * p).coerceAtMost(size.width)
                        val ulY = (layout.size.height + 1.5.dp.toPx()).coerceAtMost(size.height - 1f)
                        drawLine(
                            color = accent.copy(alpha = 0.72f),
                            start = Offset(0f, ulY),
                            end = Offset(ulEnd, ulY),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
        }
        if (explanation.isNotBlank()) {
            DevanagariRevealText(
                text = explanation,
                style = bodyStyle,
                textMeasurer = textMeasurer,
                progressProvider = {
                    val startAt = if (term.isNotBlank()) 0.25f else 0f
                    ((progressProvider() - startAt) / (1f - startAt)).coerceIn(0f, 1f)
                },
                penDotColor = accent,
                showPenDot = isActiveStep && isPlaying,
                emphasis = emphasis,
                emphasisWashColor = palette.highlighter,
                emphasisUnderlineColor = accent,
                emphasisAlpha = if (palette.isDark) 0.22f else 0.28f,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HighlightNoteBlock(
    text: String,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val style = remember(palette.inkMain, compactMode) {
        TextStyle(
            fontFamily = UiFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compactMode) 13.5.sp else 14.5.sp,
            lineHeight = if (compactMode) 21.sp else 22.5.sp,
            color = palette.inkMain,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    // Safe alpha-blended highlighter sweep behind text (no BlendMode.Multiply without offscreen layer)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val washT = (progressProvider() / 0.85f).coerceIn(0f, 1f)
                if (washT <= 0.01f) return@drawBehind
                val sweepW = size.width * washT
                drawRoundRect(
                    color = palette.highlighter.copy(alpha = if (palette.isDark) 0.22f else 0.34f),
                    topLeft = Offset.Zero,
                    size = Size(sweepW, size.height),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            }
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        DevanagariRevealText(
            text = text,
            style = style,
            textMeasurer = textMeasurer,
            progressProvider = progressProvider,
            penDotColor = palette.warnStatus,
            showPenDot = isActiveStep && isPlaying,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ExamPointBlock(
    badge: String,
    text: String,
    palette: BoardPalette,
    compactMode: Boolean,
    textMeasurer: TextMeasurer,
    isActiveStep: Boolean,
    isPlaying: Boolean,
    progressProvider: () -> Float,
) {
    val bodyStyle = remember(palette.inkMain, compactMode) {
        TextStyle(
            fontFamily = UiFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (compactMode) 13.sp else 14.sp,
            lineHeight = if (compactMode) 19.5.sp else 21.sp,
            color = palette.inkMain,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val t = (progressProvider() * 3.5f).coerceIn(0f, 1f)
                alpha = t
            }
            .clip(RoundedCornerShape(8.dp))
            .background(palette.notebookExamBg)
            .drawBehind {
                drawRect(
                    color = palette.notebookExamBar,
                    topLeft = Offset.Zero,
                    size = Size(4.dp.toPx(), size.height),
                )
            }
            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = badge.uppercase(),
                fontFamily = UiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = palette.notebookExamBar,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            DevanagariRevealText(
                text = text,
                style = bodyStyle,
                textMeasurer = textMeasurer,
                progressProvider = progressProvider,
                penDotColor = palette.notebookExamBar,
                showPenDot = isActiveStep && isPlaying,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal data class EmphasisSpanRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal fun computeEmphasisRects(
    text: String,
    emphasis: List<String>?,
    layout: TextLayoutResult,
): List<EmphasisSpanRect> {
    if (text.isEmpty() || emphasis.isNullOrEmpty() || layout.lineCount <= 0) return emptyList()
    val result = ArrayList<EmphasisSpanRect>()
    for (rawKw in emphasis) {
        val kw = rawKw.trim()
        if (kw.isEmpty()) continue
        var searchFrom = 0
        while (searchFrom < text.length) {
            val matchStart = text.indexOf(kw, startIndex = searchFrom, ignoreCase = true)
            if (matchStart < 0) break
            val matchEnd = (matchStart + kw.length).coerceAtMost(text.length)
            if (matchEnd > matchStart) {
                val startLine = layout.getLineForOffset(matchStart).coerceIn(0, layout.lineCount - 1)
                val endLine = layout.getLineForOffset((matchEnd - 1).coerceAtLeast(matchStart))
                    .coerceIn(startLine, layout.lineCount - 1)
                for (line in startLine..endLine) {
                    val lineStartOffset = layout.getLineStart(line)
                    val lineEndOffset = layout.getLineEnd(line, visibleEnd = true).coerceAtLeast(lineStartOffset)
                    val segStart = maxOf(matchStart, lineStartOffset).coerceIn(0, text.length)
                    val segEnd = minOf(matchEnd, lineEndOffset).coerceIn(segStart, text.length)
                    if (segEnd <= segStart) continue
                    val lineLeftBound = layout.getLineLeft(line)
                    val lineRightBound = layout.getLineRight(line)
                    val rawX1 = runCatching {
                        layout.getHorizontalPosition(segStart, usePrimaryDirection = true)
                    }.getOrDefault(lineLeftBound)
                    val rawX2 = runCatching {
                        if (segEnd >= lineEndOffset) {
                            lineRightBound
                        } else {
                            layout.getHorizontalPosition(segEnd, usePrimaryDirection = true)
                        }
                    }.getOrDefault(lineRightBound)
                    val l = minOf(rawX1, rawX2).coerceIn(lineLeftBound, lineRightBound)
                    val r = maxOf(rawX1, rawX2).coerceIn(l, lineRightBound)
                    if (r - l > 1f) {
                        result.add(
                            EmphasisSpanRect(
                                left = l,
                                top = layout.getLineTop(line),
                                right = r,
                                bottom = layout.getLineBottom(line),
                            )
                        )
                    }
                }
            }
            searchFrom = (matchStart + kw.length).coerceAtLeast(searchFrom + 1)
        }
    }
    return result
}

/**
 * Caches TextLayoutResult per (text, style, maxWidthPx) via rememberTextMeasurer
 * and reveals lines sequentially left-to-right with generous vertical clipRect bleed
 * so Devanagari matras and conjuncts are never clipped.
 * Supports optional inline [emphasis] keywords rendered with a safe alpha-blended
 * highlighter wash and animated marker underline after the line reveals.
 */
@Composable
internal fun DevanagariRevealText(
    text: String,
    style: TextStyle,
    textMeasurer: TextMeasurer,
    progressProvider: () -> Float,
    penDotColor: Color,
    showPenDot: Boolean,
    modifier: Modifier = Modifier,
    emphasis: List<String>? = null,
    emphasisWashColor: Color = Color(0xFFF2CC52),
    emphasisUnderlineColor: Color = penDotColor,
    emphasisAlpha: Float = 0.28f,
) {
    if (text.isEmpty()) return
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val maxW = constraints.maxWidth.coerceAtLeast(1)
        val layout = remember(text, style, maxW, textMeasurer) {
            textMeasurer.measure(
                text = text,
                style = style,
                constraints = Constraints(maxWidth = maxW),
            )
        }
        val emphasisRects = remember(text, emphasis, layout) {
            computeEmphasisRects(text, emphasis, layout)
        }
        val heightDp = with(density) { layout.size.height.toDp() }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp),
        ) {
            val rawProgress = progressProvider().coerceIn(0f, 1f)
            if (rawProgress <= 0.005f) return@Canvas
            val hasEmphasis = emphasisRects.isNotEmpty()
            val textProgress = if (hasEmphasis) (rawProgress / 0.80f).coerceIn(0f, 1f) else rawProgress
            val emphProgress = if (hasEmphasis) ((rawProgress - 0.66f) / 0.34f).coerceIn(0f, 1f) else 0f

            // Safe alpha-blended inline highlighter wash behind text (no unlayered BlendMode.Multiply)
            if (emphProgress > 0.01f) {
                val corner = CornerRadius(3.dp.toPx())
                val washColor = emphasisWashColor.copy(alpha = emphasisAlpha)
                val ulColor = emphasisUnderlineColor.copy(alpha = 0.72f)
                val ulStroke = 1.6.dp.toPx()
                for (span in emphasisRects) {
                    val spanW = (span.right - span.left) * emphProgress
                    if (spanW <= 0.5f) continue
                    val washTop = span.top + 1.dp.toPx()
                    val washH = (span.bottom - span.top - 2.dp.toPx()).coerceAtLeast(4f)
                    drawRoundRect(
                        color = washColor,
                        topLeft = Offset(span.left - 2.dp.toPx(), washTop),
                        size = Size(spanW + 4.dp.toPx(), washH),
                        cornerRadius = corner,
                    )
                    val ulY = (span.bottom - 1.dp.toPx()).coerceAtMost(size.height + 3.dp.toPx())
                    drawLine(
                        color = ulColor,
                        start = Offset(span.left, ulY),
                        end = Offset(span.left + spanW, ulY),
                        strokeWidth = ulStroke,
                        cap = StrokeCap.Round,
                    )
                }
            }

            drawRevealTextLayout(
                layout = layout,
                progress = textProgress,
                topBleedPx = 8.dp.toPx(),
                bottomBleedPx = 10.dp.toPx(),
                penDotColor = penDotColor,
                showPenDot = showPenDot,
            )
        }
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRevealTextLayout(
    layout: TextLayoutResult,
    progress: Float,
    topBleedPx: Float,
    bottomBleedPx: Float,
    penDotColor: Color,
    showPenDot: Boolean,
    clipWidthPx: Float = size.width,
) {
    val lineCount = layout.lineCount
    if (lineCount <= 0) return
    val maxRight = clipWidthPx.coerceAtLeast(layout.size.width.toFloat())

    if (progress >= 0.995f) {
        clipRect(
            left = -4f,
            top = -topBleedPx,
            right = maxRight + 6f,
            bottom = layout.size.height + bottomBleedPx,
        ) {
            drawText(textLayoutResult = layout)
        }
        return
    }

    // Weight reveal proportionally by each line's rendered width so short trailing lines don't stall
    var totalW = 0f
    for (i in 0 until lineCount) {
        totalW += (layout.getLineRight(i) - layout.getLineLeft(i)).coerceAtLeast(1f)
    }
    if (totalW <= 0f) totalW = 1f

    val targetDist = totalW * progress
    var accum = 0f
    var activeLine = 0
    var activeLineT = 0f

    for (i in 0 until lineCount) {
        val lw = (layout.getLineRight(i) - layout.getLineLeft(i)).coerceAtLeast(1f)
        if (targetDist >= accum + lw) {
            accum += lw
            activeLine = (i + 1).coerceAtMost(lineCount - 1)
            activeLineT = if (i == lineCount - 1) 1f else 0f
        } else {
            activeLine = i
            activeLineT = ((targetDist - accum) / lw).coerceIn(0f, 1f)
            break
        }
    }

    // 1) Draw all already-completed lines in a single clipRect (zero seam, Devanagari-safe bleed)
    val lineBleedPx = maxOf(topBleedPx * 0.75f, 4f)
    if (activeLine > 0) {
        val completedBottom = layout.getLineBottom(activeLine - 1) + lineBleedPx
        clipRect(
            left = -4f,
            top = -topBleedPx,
            right = maxRight + 6f,
            bottom = completedBottom,
        ) {
            drawText(textLayoutResult = layout)
        }
    }

    // 2) Draw active line left-to-right with Devanagari-safe vertical bleed
    if (activeLineT > 0.005f) {
        val lineLeft = layout.getLineLeft(activeLine)
        val lineRight = layout.getLineRight(activeLine)
        val lineW = (lineRight - lineLeft).coerceAtLeast(1f)
        val revealRight = lineLeft + lineW * activeLineT
        val clipTop = if (activeLine == 0) -topBleedPx else layout.getLineTop(activeLine) - lineBleedPx
        val clipBottom = if (activeLine == lineCount - 1) layout.size.height + bottomBleedPx else layout.getLineBottom(activeLine) + lineBleedPx

        clipRect(
            left = (lineLeft - 4f).coerceAtLeast(-4f),
            top = clipTop,
            right = revealRight + 6f,
            bottom = clipBottom,
        ) {
            drawText(textLayoutResult = layout)
        }

        if (showPenDot && activeLineT < 0.99f) {
            val dotY = (layout.getLineTop(activeLine) + layout.getLineBottom(activeLine)) * 0.56f
            drawCircle(
                color = penDotColor.copy(alpha = 0.85f),
                radius = 2.6.dp.toPx(),
                center = Offset(revealRight.coerceIn(2f, maxRight.coerceAtLeast(2f)), dotY),
            )
        }
    }
}
