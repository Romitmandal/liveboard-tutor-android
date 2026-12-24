package com.romit.liveboardtutor.ui.components

import android.graphics.PathMeasure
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romit.liveboardtutor.data.BoardElement
import com.romit.liveboardtutor.data.ElementType
import com.romit.liveboardtutor.data.LessonParser
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.LessonStep
import com.romit.liveboardtutor.data.elementRevealFraction
import com.romit.liveboardtutor.data.isElementVisibleAt
import com.romit.liveboardtutor.ui.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private object BoardBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(8)

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

private const val PREVIOUS_STEP_DIM_ALPHA = 0.36f

@Composable
fun WhiteboardCanvas(
    lessonId: String?,
    previousElements: List<BoardElement>,
    step: LessonStep?,
    stepProgress: Float,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    diagramsFolderUri: String?,
    repository: LessonRepository,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val darkBoard = colorScheme.surface.luminance() < 0.4f
    val boardBg = if (darkBoard) Color(0xFF0E131C) else Color(0xFFFAFBFD)
    val boardBorder = if (darkBoard) Color(0xFF233044) else Color(0xFFDDE3EE)
    val dotColor = if (darkBoard) Color(0xFF1F2B3D) else Color(0xFFD8E0EC)

    val textMeasurer = rememberTextMeasurer()
    var scale by remember(lessonId) { mutableFloatStateOf(1f) }
    var pan by remember(lessonId) { mutableStateOf(Offset.Zero) }

    val loadedImages = remember(lessonId, diagramsFolderUri) { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(lessonId, step?.id, previousElements.size, diagramsFolderUri) {
        if (lessonId.isNullOrBlank()) return@LaunchedEffect
        val allImageElements = (previousElements + step?.elements.orEmpty())
            .filter { it.type == ElementType.IMAGE && !it.imagePath.isNullOrBlank() }
        for (el in allImageElements) {
            val cacheKey = "$lessonId|${diagramsFolderUri.orEmpty()}|${el.imagePath}"
            val cached = BoardBitmapCache.get(cacheKey)
            if (cached != null) {
                loadedImages[el.id] = cached
                continue
            }
            val decoded = withContext(Dispatchers.IO) {
                repository.loadImageBitmap(lessonId, el.imagePath, diagramsFolderUri, maxDim = 1024)
            }
            if (decoded != null) {
                BoardBitmapCache.put(cacheKey, decoded)
                loadedImages[el.id] = decoded
            }
        }
    }

    val isTransformed = scale > 1.04f || abs(pan.x) > 4f || abs(pan.y) > 4f
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(boardBg)
            .border(1.dp, boardBorder, shape)
            .pointerInput(lessonId) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = 1f
                        pan = Offset.Zero
                    }
                )
            }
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
            drawDotGrid(dotColor, stepPx = 24.dp.toPx(), radiusPx = 1.15.dp.toPx())

            if (previousElements.isEmpty() && (step == null || step.elements.isEmpty())) return@Canvas

            val padX = (size.width * 0.035f).coerceIn(10f, 24f)
            val padY = (size.height * 0.04f).coerceIn(10f, 24f)
            val innerW = (size.width - padX * 2f).coerceAtLeast(1f)
            val innerH = (size.height - padY * 2f).coerceAtLeast(1f)

            val center = Offset(size.width / 2f, size.height / 2f)
            fun mapPoint(nx: Float, ny: Float): Offset {
                val baseX = padX + nx * innerW
                val baseY = padY + ny * innerH
                return Offset(
                    x = center.x + (baseX - center.x) * scale + pan.x,
                    y = center.y + (baseY - center.y) * scale + pan.y,
                )
            }

            // 1) Completed elements from previous steps (softly dimmed for visual hierarchy)
            for (el in previousElements) {
                drawBoardElement(
                    el = el,
                    bitmap = loadedImages[el.id],
                    mapPoint = ::mapPoint,
                    boardW = innerW * scale,
                    boardH = innerH * scale,
                    rawT = 1f,
                    easedT = 1f,
                    dimFactor = PREVIOUS_STEP_DIM_ALPHA,
                    scale = scale,
                    darkBoard = darkBoard,
                    textMeasurer = textMeasurer,
                    drawStylus = false,
                )
            }

            // 2) Active step elements snap in crisply (320 ms ease-out) at trigger timestamp
            if (step != null) {
                for (el in step.elements) {
                    if (!isElementVisibleAt(currentPositionMs, durationMs, isPlaying, el, step)) continue
                    val rawT = elementRevealFraction(currentPositionMs, durationMs, el, step)
                    val easedT = easeOutCubic(rawT)
                    val drawStylusTip = isPlaying && rawT > 0.01f && rawT < 0.99f
                    drawBoardElement(
                        el = el,
                        bitmap = loadedImages[el.id],
                        mapPoint = ::mapPoint,
                        boardW = innerW * scale,
                        boardH = innerH * scale,
                        rawT = rawT,
                        easedT = easedT,
                        dimFactor = 1f,
                        scale = scale,
                        darkBoard = darkBoard,
                        textMeasurer = textMeasurer,
                        drawStylus = drawStylusTip,
                    )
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
                color = colorScheme.surface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(999.dp),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(999.dp)),
            ) {
                Text(
                    text = "Tap Play to animate ${step.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // Explicit "Reset View" button when zoomed or panned
        AnimatedVisibility(
            visible = isTransformed,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
        ) {
            Surface(
                onClick = {
                    scale = 1f
                    pan = Offset.Zero
                },
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 2.dp,
                modifier = Modifier.border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(999.dp)),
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
                        color = colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawBoardElement(
    el: BoardElement,
    bitmap: ImageBitmap?,
    mapPoint: (Float, Float) -> Offset,
    boardW: Float,
    boardH: Float,
    rawT: Float,
    easedT: Float,
    dimFactor: Float,
    scale: Float,
    darkBoard: Boolean,
    textMeasurer: TextMeasurer,
    drawStylus: Boolean,
) {
    val baseColor = adaptColorForBoard(LessonParser.parseColor(el.colorHex), darkBoard)
        .let { it.copy(alpha = it.alpha * dimFactor) }
    val customFill = el.fillColorHex?.let {
        adaptColorForBoard(LessonParser.parseColor(it), darkBoard)
            .let { c -> c.copy(alpha = c.alpha * dimFactor) }
    }
    val strokePx = (el.strokeWidth.dp.toPx() * scale).coerceIn(1.5f, 18f)

    when (el.type) {
        ElementType.BOX -> drawAnimatedBox(
            el = el,
            mapPoint = mapPoint,
            boardW = boardW,
            boardH = boardH,
            rawT = rawT,
            easedT = easedT,
            inkColor = baseColor,
            fillOverride = customFill,
            strokePx = strokePx,
            dimFactor = dimFactor,
            darkBoard = darkBoard,
            textMeasurer = textMeasurer,
            drawStylus = drawStylus,
        )

        ElementType.CIRCLE, ElementType.ELLIPSE -> drawAnimatedOval(
            el = el,
            mapPoint = mapPoint,
            boardW = boardW,
            boardH = boardH,
            rawT = rawT,
            easedT = easedT,
            inkColor = baseColor,
            fillOverride = customFill,
            strokePx = strokePx,
            dimFactor = dimFactor,
            darkBoard = darkBoard,
            textMeasurer = textMeasurer,
            drawStylus = drawStylus,
        )

        ElementType.ARROW -> drawAnimatedArrow(
            el = el,
            mapPoint = mapPoint,
            rawT = rawT,
            easedT = easedT,
            inkColor = baseColor,
            strokePx = strokePx,
            dimFactor = dimFactor,
            scale = scale,
            textMeasurer = textMeasurer,
            drawStylus = drawStylus,
        )

        ElementType.LINE -> drawAnimatedLine(
            el = el,
            mapPoint = mapPoint,
            easedT = easedT,
            inkColor = baseColor,
            strokePx = strokePx,
            drawStylus = drawStylus,
        )

        ElementType.TEXT -> drawAnimatedText(
            el = el,
            mapPoint = mapPoint,
            boardW = boardW,
            boardH = boardH,
            rawT = rawT,
            easedT = easedT,
            inkColor = baseColor,
            dimFactor = dimFactor,
            textMeasurer = textMeasurer,
        )

        ElementType.HIGHLIGHT, ElementType.UNDERLINE -> drawAnimatedHighlight(
            el = el,
            mapPoint = mapPoint,
            boardW = boardW,
            boardH = boardH,
            easedT = easedT,
            inkColor = baseColor,
            strokePx = strokePx,
            dimFactor = dimFactor,
            darkBoard = darkBoard,
        )

        ElementType.PATH -> drawAnimatedPath(
            el = el,
            mapPoint = mapPoint,
            easedT = easedT,
            inkColor = baseColor,
            strokePx = strokePx,
            drawStylus = drawStylus,
        )

        ElementType.IMAGE -> drawAnimatedImage(
            el = el,
            bitmap = bitmap,
            mapPoint = mapPoint,
            boardW = boardW,
            boardH = boardH,
            easedT = easedT,
            dimFactor = dimFactor,
            inkColor = baseColor,
            darkBoard = darkBoard,
            textMeasurer = textMeasurer,
        )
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

private fun DrawScope.drawAnimatedBox(
    el: BoardElement,
    mapPoint: (Float, Float) -> Offset,
    boardW: Float,
    boardH: Float,
    rawT: Float,
    easedT: Float,
    inkColor: Color,
    fillOverride: Color?,
    strokePx: Float,
    dimFactor: Float,
    darkBoard: Boolean,
    textMeasurer: TextMeasurer,
    drawStylus: Boolean,
) {
    val tl = mapPoint(el.x, el.y)
    val w = (el.w * boardW).coerceAtLeast(12f)
    val h = (el.h * boardH).coerceAtLeast(12f)
    val corner = (min(w, h) * 0.14f).coerceIn(8f, 24f)

    val fillAlpha = ((rawT - 0.1f) / 0.65f).coerceIn(0f, 1f) * (if (darkBoard) 0.22f else 0.11f) * dimFactor
    val fillBase = fillOverride ?: inkColor
    drawRoundRect(
        color = fillBase.copy(alpha = fillAlpha),
        topLeft = tl,
        size = Size(w, h),
        cornerRadius = CornerRadius(corner, corner),
    )

    val fullPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(tl, Size(w, h)),
                cornerRadius = CornerRadius(corner, corner),
            )
        )
    }
    drawMeasuredSegment(fullPath, easedT, inkColor, strokePx, el.dashed, drawStylus)

    if (!el.text.isNullOrBlank()) {
        val textAlpha = ((rawT - 0.22f) / 0.55f).coerceIn(0f, 1f) * dimFactor
        if (textAlpha > 0.01f) {
            val textColor = if (darkBoard) {
                lerp(inkColor.copy(alpha = 1f), Color(0xFFF8FAFC), 0.72f).copy(alpha = textAlpha)
            } else {
                lerp(inkColor.copy(alpha = 1f), Color(0xFF0F172A), 0.55f).copy(alpha = textAlpha)
            }
            drawFittedBoxText(
                text = el.text,
                rectTopLeft = tl,
                rectSize = Size(w, h),
                color = textColor,
                preferredSp = el.fontSizeSp,
                bold = true,
                textMeasurer = textMeasurer,
            )
        }
    }
}

private fun DrawScope.drawAnimatedOval(
    el: BoardElement,
    mapPoint: (Float, Float) -> Offset,
    boardW: Float,
    boardH: Float,
    rawT: Float,
    easedT: Float,
    inkColor: Color,
    fillOverride: Color?,
    strokePx: Float,
    dimFactor: Float,
    darkBoard: Boolean,
    textMeasurer: TextMeasurer,
    drawStylus: Boolean,
) {
    val tl = mapPoint(el.x, el.y)
    val rawW = (el.w * boardW).coerceAtLeast(14f)
    val rawH = (el.h * boardH).coerceAtLeast(14f)
    val (ovalTl, ovalSize) = if (el.type == ElementType.CIRCLE) {
        val d = min(rawW, rawH)
        Offset(tl.x + (rawW - d) / 2f, tl.y + (rawH - d) / 2f) to Size(d, d)
    } else {
        tl to Size(rawW, rawH)
    }

    val fillAlpha = ((rawT - 0.1f) / 0.65f).coerceIn(0f, 1f) * (if (darkBoard) 0.24f else 0.12f) * dimFactor
    drawOval(
        color = (fillOverride ?: inkColor).copy(alpha = fillAlpha),
        topLeft = ovalTl,
        size = ovalSize,
    )

    val fullPath = Path().apply {
        addOval(Rect(ovalTl, ovalSize))
    }
    drawMeasuredSegment(fullPath, easedT, inkColor, strokePx, el.dashed, drawStylus)

    if (!el.text.isNullOrBlank()) {
        val textAlpha = ((rawT - 0.25f) / 0.5f).coerceIn(0f, 1f) * dimFactor
        if (textAlpha > 0.01f) {
            val textColor = if (darkBoard) {
                lerp(inkColor.copy(alpha = 1f), Color(0xFFF8FAFC), 0.72f).copy(alpha = textAlpha)
            } else {
                lerp(inkColor.copy(alpha = 1f), Color(0xFF0F172A), 0.55f).copy(alpha = textAlpha)
            }
            drawFittedBoxText(
                text = el.text,
                rectTopLeft = ovalTl,
                rectSize = ovalSize,
                color = textColor,
                preferredSp = el.fontSizeSp,
                bold = true,
                textMeasurer = textMeasurer,
            )
        }
    }
}

private fun DrawScope.drawAnimatedArrow(
    el: BoardElement,
    mapPoint: (Float, Float) -> Offset,
    rawT: Float,
    easedT: Float,
    inkColor: Color,
    strokePx: Float,
    dimFactor: Float,
    scale: Float,
    textMeasurer: TextMeasurer,
    drawStylus: Boolean,
) {
    val start = mapPoint(el.x1, el.y1)
    val end = mapPoint(el.x2, el.y2)
    val lineFrac = (easedT / 0.85f).coerceIn(0f, 1f)
    val currentEnd = Offset(
        start.x + (end.x - start.x) * lineFrac,
        start.y + (end.y - start.y) * lineFrac,
    )

    drawLine(
        color = inkColor,
        start = start,
        end = currentEnd,
        strokeWidth = strokePx,
        cap = StrokeCap.Round,
        pathEffect = if (el.dashed) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null,
    )

    val headT = ((rawT - 0.65f) / 0.35f).coerceIn(0f, 1f)
    if (headT > 0.01f) {
        val angle = atan2(end.y - start.y, end.x - start.x)
        val wingLen = (11.dp.toPx() * scale).coerceIn(10f, 26f) * easeOutCubic(headT)
        val spread = 0.52f
        val left = Offset(
            end.x - wingLen * cos(angle - spread),
            end.y - wingLen * sin(angle - spread),
        )
        val right = Offset(
            end.x - wingLen * cos(angle + spread),
            end.y - wingLen * sin(angle + spread),
        )
        val headPath = Path().apply {
            moveTo(left.x, left.y)
            lineTo(end.x, end.y)
            lineTo(right.x, right.y)
        }
        drawPath(
            path = headPath,
            color = inkColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    if (drawStylus) {
        drawStylusDot(currentEnd, inkColor, strokePx)
    }

    if (!el.text.isNullOrBlank() && rawT >= 0.4f) {
        val alpha = ((rawT - 0.4f) / 0.4f).coerceIn(0f, 1f) * dimFactor
        val mid = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f)
        val result = textMeasurer.measure(
            text = el.text,
            style = TextStyle(
                color = inkColor.copy(alpha = alpha),
                fontSize = (el.fontSizeSp ?: 11.5f).sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        drawText(
            textLayoutResult = result,
            topLeft = Offset(mid.x - result.size.width / 2f, mid.y - result.size.height - 6.dp.toPx()),
        )
    }
}

private fun DrawScope.drawAnimatedLine(
    el: BoardElement,
    mapPoint: (Float, Float) -> Offset,
    easedT: Float,
    inkColor: Color,
    strokePx: Float,
    drawStylus: Boolean,
) {
    val start = mapPoint(el.x1, el.y1)
    val end = mapPoint(el.x2, el.y2)
    val cur = Offset(
        start.x + (end.x - start.x) * easedT,
        start.y + (end.y - start.y) * easedT,
    )
    drawLine(
        color = inkColor,
        start = start,
        end = cur,
        strokeWidth = strokePx,
        cap = StrokeCap.Round,
        pathEffect = if (el.dashed) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null,
    )
    if (drawStylus) {
        drawStylusDot(cur, inkColor, strokePx)
    }
}

private fun DrawScope.drawAnimatedText(
    el: BoardElement,
    mapPoint: (Float, Float) -> Offset,
    boardW: Float,
    boardH: Float,
    rawT: Float,
    easedT: Float,
    inkColor: Color,
    dimFactor: Float,
    textMeasurer: TextMeasurer,
) {
    val text = el.text.orEmpty()
    if (text.isBlank()) return
    val tl = mapPoint(el.x, el.y)
    val maxWidthPx = if (el.w > 0.02f) (el.w * boardW).roundToInt().coerceAtLeast(60)
    else (boardW * 0.88f).roundToInt().coerceAtLeast(60)
    val fontSizePx = if (el.fontSizeSp != null) {
        el.fontSizeSp.sp.toPx()
    } else {
        (min(boardW, boardH) * 0.052f).coerceIn(12.sp.toPx(), 22.sp.toPx())
    }
    val style = TextStyle(
        color = inkColor.copy(alpha = (rawT * 1.6f).coerceIn(0f, 1f) * dimFactor),
        fontSize = fontSizePx.toSp(),
        fontWeight = if (el.bold) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.Center,
        lineHeight = (fontSizePx * 1.24f).toSp(),
    )
    val measured = textMeasurer.measure(
        text = text,
        style = style,
        constraints = Constraints(maxWidth = maxWidthPx),
    )
    val xOffset = if (el.w > 0.02f) {
        tl.x + (el.w * boardW - measured.size.width) / 2f
    } else {
        tl.x
    }
    val revealRight = xOffset + measured.size.width * easedT
    clipRect(
        left = xOffset - 4f,
        top = tl.y - 4f,
        right = revealRight + 8f,
        bottom = tl.y + measured.size.height + 6f,
    ) {
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(xOffset, tl.y + (1f - easedT) * 5f),
        )
    }
}

private fun DrawScope.drawAnimatedHighlight(
    el: BoardElement,
    mapPoint: (Float, Float) -> Offset,
    boardW: Float,
    boardH: Float,
    easedT: Float,
    inkColor: Color,
    strokePx: Float,
    dimFactor: Float,
    darkBoard: Boolean,
) {
    val alpha = (if (darkBoard) 0.42f else 0.30f) * dimFactor
    if (el.w > 0f && el.h > 0f) {
        val tl = mapPoint(el.x, el.y)
        val curW = (el.w * boardW * easedT).coerceAtLeast(1f)
        val h = (el.h * boardH).coerceAtLeast(strokePx * 1.4f)
        drawRoundRect(
            color = inkColor.copy(alpha = alpha),
            topLeft = tl,
            size = Size(curW, h),
            cornerRadius = CornerRadius(h / 2f, h / 2f),
        )
    } else {
        val start = mapPoint(el.x1, el.y1)
        val end = mapPoint(el.x2, el.y2)
        val cur = Offset(
            start.x + (end.x - start.x) * easedT,
            start.y + (end.y - start.y) * easedT,
        )
        drawLine(
            color = inkColor.copy(alpha = if (el.type == ElementType.UNDERLINE) 0.85f * dimFactor else alpha),
            start = start,
            end = cur,
            strokeWidth = if (el.type == ElementType.UNDERLINE) strokePx else strokePx * 3.5f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawAnimatedPath(
    el: BoardElement,
    mapPoint: (Float, Float) -> Offset,
    easedT: Float,
    inkColor: Color,
    strokePx: Float,
    drawStylus: Boolean,
) {
    if (el.points.size < 2) return
    val path = Path().apply {
        val first = mapPoint(el.points.first().x, el.points.first().y)
        moveTo(first.x, first.y)
        for (i in 1 until el.points.size) {
            val pt = mapPoint(el.points[i].x, el.points[i].y)
            lineTo(pt.x, pt.y)
        }
    }
    drawMeasuredSegment(path, easedT, inkColor, strokePx, el.dashed, drawStylus)
}

private fun DrawScope.drawAnimatedImage(
    el: BoardElement,
    bitmap: ImageBitmap?,
    mapPoint: (Float, Float) -> Offset,
    boardW: Float,
    boardH: Float,
    easedT: Float,
    dimFactor: Float,
    inkColor: Color,
    darkBoard: Boolean,
    textMeasurer: TextMeasurer,
) {
    val tl = mapPoint(el.x, el.y)
    val boxW = (el.w * boardW).coerceAtLeast(24f)
    val boxH = (el.h * boardH).coerceAtLeast(24f)
    val corner = CornerRadius(12f, 12f)

    if (bitmap == null) {
        drawRoundRect(
            color = inkColor.copy(alpha = (if (darkBoard) 0.16f else 0.08f) * easedT),
            topLeft = tl,
            size = Size(boxW, boxH),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = inkColor.copy(alpha = 0.55f * easedT),
            topLeft = tl,
            size = Size(boxW, boxH),
            cornerRadius = corner,
            style = Stroke(width = 1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
        )
        val label = el.imagePath?.substringAfterLast('/')?.let { "Image: $it" } ?: "Image missing"
        drawFittedBoxText(
            text = label,
            rectTopLeft = tl,
            rectSize = Size(boxW, boxH),
            color = inkColor.copy(alpha = 0.85f * easedT),
            preferredSp = 11f,
            bold = false,
            textMeasurer = textMeasurer,
        )
        return
    }

    val aspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
    val boxAspect = boxW / boxH
    val drawW: Float
    val drawH: Float
    if (aspect > boxAspect) {
        drawW = boxW
        drawH = boxW / aspect
    } else {
        drawH = boxH
        drawW = boxH * aspect
    }
    val offsetX = tl.x + (boxW - drawW) / 2f
    val offsetY = tl.y + (boxH - drawH) / 2f
    drawImage(
        image = bitmap,
        dstOffset = IntOffset(offsetX.roundToInt(), offsetY.roundToInt()),
        dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
        alpha = easedT * dimFactor,
    )
}

private fun DrawScope.drawMeasuredSegment(
    fullPath: Path,
    progress: Float,
    color: Color,
    strokePx: Float,
    dashed: Boolean,
    drawStylus: Boolean,
) {
    val androidPath = fullPath.asAndroidPath()
    val measure = PathMeasure(androidPath, false)
    val totalLength = measure.length
    if (totalLength <= 0.1f) return
    val stopDistance = totalLength * progress.coerceIn(0f, 1f)
    val partial = android.graphics.Path()
    measure.getSegment(0f, stopDistance, partial, true)
    drawPath(
        path = partial.asComposePath(),
        color = color,
        style = Stroke(
            width = strokePx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null,
        ),
    )
    if (drawStylus) {
        val pos = FloatArray(2)
        if (measure.getPosTan(stopDistance, pos, null)) {
            drawStylusDot(Offset(pos[0], pos[1]), color, strokePx)
        }
    }
}

private fun DrawScope.drawStylusDot(point: Offset, color: Color, strokePx: Float) {
    drawCircle(
        color = color.copy(alpha = 0.28f),
        radius = strokePx * 2.6f,
        center = point,
    )
    drawCircle(
        color = Color.White,
        radius = strokePx * 1.15f,
        center = point,
    )
    drawCircle(
        color = color,
        radius = strokePx * 0.72f,
        center = point,
    )
}

private fun DrawScope.drawFittedBoxText(
    text: String,
    rectTopLeft: Offset,
    rectSize: Size,
    color: Color,
    preferredSp: Float?,
    bold: Boolean,
    textMeasurer: TextMeasurer,
) {
    val padX = (rectSize.width * 0.09f).coerceIn(6f, 20f)
    val padY = (rectSize.height * 0.09f).coerceIn(5f, 16f)
    val availW = (rectSize.width - padX * 2f).roundToInt().coerceAtLeast(24)
    val availH = (rectSize.height - padY * 2f).coerceAtLeast(14f)

    var candidateSp = preferredSp ?: ((min(rectSize.width, rectSize.height) / density) * 0.22f)
        .coerceIn(10.5f, 19f)
    var measured = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = color,
            fontSize = candidateSp.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = (candidateSp * 1.18f).sp,
        ),
        constraints = Constraints(maxWidth = availW),
    )

    while (measured.size.height > availH && candidateSp > 8.5f) {
        candidateSp -= 1.1f
        measured = textMeasurer.measure(
            text = text,
            style = TextStyle(
                color = color,
                fontSize = candidateSp.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                lineHeight = (candidateSp * 1.16f).sp,
            ),
            constraints = Constraints(maxWidth = availW),
        )
    }

    drawText(
        textLayoutResult = measured,
        topLeft = Offset(
            x = rectTopLeft.x + (rectSize.width - measured.size.width) / 2f,
            y = rectTopLeft.y + (rectSize.height - measured.size.height) / 2f,
        ),
    )
}

private fun adaptColorForBoard(color: Color, darkBoard: Boolean): Color {
    val lum = color.luminance()
    return when {
        darkBoard && lum < 0.12f -> lerp(color, Color(0xFFE2E8F0), 0.72f)
        !darkBoard && lum > 0.86f -> lerp(color, Color(0xFF1E293B), 0.65f)
        else -> color
    }
}

private fun easeOutCubic(t: Float): Float = 1f - (1f - t.coerceIn(0f, 1f)).pow(3)
