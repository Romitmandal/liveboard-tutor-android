package com.romit.liveboardtutor.ui.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romit.liveboardtutor.data.BoardElement
import com.romit.liveboardtutor.data.ElementStageProgress
import com.romit.liveboardtutor.data.ElementType
import com.romit.liveboardtutor.data.LessonParser
import com.romit.liveboardtutor.ui.theme.BoardFontFamily
import com.romit.liveboardtutor.ui.theme.BoardPalette
import com.romit.liveboardtutor.ui.theme.harmonizeElementColor
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PRIMARY_STROKE_DP = 2.5f
private const val SECONDARY_STROKE_DP = 1.9f
private const val SKETCH_JITTER_DP = 1.35f

private val DashEffectPrimary = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
private val DashEffectPlaceholder = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))

data class ElementRenderContext(
    val boardW: Float,
    val boardH: Float,
    val boardWidthDp: Float,
    val padX: Float,
    val padY: Float,
    val palette: BoardPalette,
    val textMeasurer: TextMeasurer,
    val pathCache: SketchPathCache,
    val pathDrawer: ReusablePathDrawer,
    val dimFactor: Float,
    val drawPenTip: Boolean,
    val loadedImage: ImageBitmap?,
    val colorCache: MutableMap<String, Color> = HashMap(),
) {
    val roughnessKey: Int = if (palette.isDark) 2 else 1

    fun baseInkColor(el: BoardElement): Color {
        val hex = el.colorHex
        colorCache[hex]?.let { return it }
        val parsed = LessonParser.parseColor(hex, fallback = palette.accentBlue)
        val harmonized = harmonizeElementColor(parsed, palette)
        colorCache[hex] = harmonized
        return harmonized
    }

    fun fillWashColor(el: BoardElement, fallbackInk: Color): Color {
        val hex = el.fillColorHex ?: return fallbackInk
        val key = "fill:$hex"
        colorCache[key]?.let { return it }
        val harmonized = harmonizeElementColor(LessonParser.parseColor(hex, fallback = fallbackInk), palette)
        colorCache[key] = harmonized
        return harmonized
    }

    fun strokePx(el: BoardElement, isPrimaryShape: Boolean): Float {
        val defaultDp = if (isPrimaryShape) PRIMARY_STROKE_DP else SECONDARY_STROKE_DP
        // Map legacy default (3.2f) to calm classroom marker weight while honoring explicit thin/thick overrides
        val strokeDp = if (kotlin.math.abs(el.strokeWidth - 3.2f) < 0.05f) {
            defaultDp
        } else {
            el.strokeWidth.coerceIn(1.3f, 5.5f)
        }
        return strokeDp
    }

    /**
     * Scales board typography proportionally to canvas width in sp/dp so split-screen never overlaps.
     */
    fun openTextSizeSp(el: BoardElement): Float {
        el.fontSizeSp?.let { return it.coerceIn(10f, 26f) }
        val scaleBase = boardWidthDp.coerceAtLeast(240f)
        val rawText = el.text.orEmpty()
        val baseSp = if (el.bold) {
            (scaleBase * 0.049f).coerceIn(13.5f, 22f)
        } else {
            (scaleBase * 0.040f).coerceIn(11.5f, 18.5f)
        }
        // Prevent long single-line formulas/equations from wrapping onto 2 lines in compact split-screen
        val singleLineLong = el.bold && !rawText.contains('\n') && rawText.length > 24
        return if (singleLineLong) {
            val shrink = (25f / rawText.length.toFloat()).coerceIn(0.68f, 1f)
            (baseSp * shrink).coerceIn(11f, 19f)
        } else {
            baseSp
        }
    }

    fun shapeLabelBaseSp(el: BoardElement, rectSizePx: Size, density: Float): Float {
        el.fontSizeSp?.let { return it.coerceIn(9.5f, 22f) }
        val widthSp = (boardWidthDp * 0.038f).coerceIn(11.5f, 17.5f)
        val boxMinDp = min(rectSizePx.width, rectSizePx.height) / density.coerceAtLeast(1f)
        return min(widthSp, (boxMinDp * 0.25f).coerceIn(10.5f, 17.5f))
    }
}

interface VisualElementRenderer {
    fun DrawScope.render(
        el: BoardElement,
        stage: ElementStageProgress,
        ctx: ElementRenderContext,
    )
}

/**
 * Modular registry mapping ElementType -> dedicated VisualElementRenderer.
 * Primary keys: box, circle, arrow, text, image (plus ellipse, line, highlight, underline, path).
 */
object ElementRendererRegistry {
    private val boxRenderer = BoxRenderer()
    private val circleRenderer = CircleRenderer()
    private val arrowRenderer = ArrowRenderer()
    private val textRenderer = TextRenderer()
    private val highlightRenderer = HighlightRenderer()
    private val freehandPathRenderer = FreehandPathRenderer()
    private val imageRenderer = ImageRenderer()

    private val renderers: Map<ElementType, VisualElementRenderer> = mapOf(
        ElementType.BOX to boxRenderer,
        ElementType.CIRCLE to circleRenderer,
        ElementType.ELLIPSE to circleRenderer,
        ElementType.ARROW to arrowRenderer,
        ElementType.LINE to arrowRenderer,
        ElementType.TEXT to textRenderer,
        ElementType.HIGHLIGHT to highlightRenderer,
        ElementType.UNDERLINE to highlightRenderer,
        ElementType.PATH to freehandPathRenderer,
        ElementType.IMAGE to imageRenderer,
    )

    fun rendererFor(type: ElementType): VisualElementRenderer =
        renderers[type] ?: boxRenderer
}

private class BoxRenderer : VisualElementRenderer {
    override fun DrawScope.render(
        el: BoardElement,
        stage: ElementStageProgress,
        ctx: ElementRenderContext,
    ) {
        val left = ctx.padX + el.x * ctx.boardW
        val top = ctx.padY + el.y * ctx.boardH
        val w = (el.w * ctx.boardW).coerceAtLeast(14f)
        val h = (el.h * ctx.boardH).coerceAtLeast(14f)
        val corner = (min(w, h) * 0.14f).coerceIn(6.dp.toPx(), 16.dp.toPx())
        val jitterPx = SKETCH_JITTER_DP.dp.toPx()

        val strokePx = ctx.strokePx(el, isPrimaryShape = true).dp.toPx()
        val inkColor = ctx.baseInkColor(el)
        val washColor = ctx.fillWashColor(el, inkColor)

        val key = SketchPathKey(
            elementId = el.id,
            type = ElementType.BOX,
            widthInt = w.roundToInt(),
            heightInt = h.roundToInt(),
            roughnessKey = ctx.roughnessKey,
        )
        val fullPath = ctx.pathCache.getOrCreate(key) {
            SketchPathGenerator.buildBoxPath(el.id, w, h, corner, jitterPx)
        }

        translate(left = left, top = top) {
            // Very light tinted wash fades gently after outline passes ~60% (no neon solid fills)
            val washMaxAlpha = if (el.fillColorHex != null) 0.14f else ctx.palette.shapeWashAlpha
            val washAlpha = washMaxAlpha * stage.fillT * ctx.dimFactor
            if (washAlpha > 0.004f) {
                drawPath(
                    path = fullPath,
                    color = washColor.copy(alpha = washAlpha),
                )
            }

            // Stage 1: Progressive perimeter outline (top -> right -> bottom -> left)
            val segment = ctx.pathDrawer.measureSegment(fullPath, stage.outlineEasedT)
            if (segment != null) {
                drawPath(
                    path = segment,
                    color = inkColor.copy(alpha = ctx.dimFactor),
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (el.dashed) DashEffectPrimary else null,
                    ),
                )
            }

            if (ctx.drawPenTip && stage.outlineRawT > 0.01f && stage.outlineRawT < 0.99f) {
                ctx.pathDrawer.segmentTip(fullPath, stage.outlineEasedT)?.let { tip ->
                    drawCalmPenTip(tip, inkColor, strokePx, ctx.palette.surfaceElevated)
                }
            }

            // Stage 2: Label reveals left-to-right via clipRect AFTER outline passes ~78% (+ 60 ms pen lift)
            val text = el.text
            if (!text.isNullOrBlank() && stage.labelRawT > 0.005f) {
                val labelColor = lerp(inkColor, ctx.palette.inkMain, if (ctx.palette.isDark) 0.58f else 0.68f)
                    .copy(alpha = ctx.dimFactor)
                drawFittedShapeLabel(
                    text = text,
                    rectSize = Size(w, h),
                    color = labelColor,
                    preferredSp = ctx.shapeLabelBaseSp(el, Size(w, h), density),
                    bold = true,
                    revealT = stage.labelEasedT,
                    textMeasurer = ctx.textMeasurer,
                )
            }
        }
    }
}

private class CircleRenderer : VisualElementRenderer {
    override fun DrawScope.render(
        el: BoardElement,
        stage: ElementStageProgress,
        ctx: ElementRenderContext,
    ) {
        val rawLeft = ctx.padX + el.x * ctx.boardW
        val rawTop = ctx.padY + el.y * ctx.boardH
        val rawW = (el.w * ctx.boardW).coerceAtLeast(16f)
        val rawH = (el.h * ctx.boardH).coerceAtLeast(16f)

        val (left, top, w, h) = if (el.type == ElementType.CIRCLE) {
            val d = min(rawW, rawH)
            FloatQuad(rawLeft + (rawW - d) / 2f, rawTop + (rawH - d) / 2f, d, d)
        } else {
            FloatQuad(rawLeft, rawTop, rawW, rawH)
        }

        val jitterPx = (SKETCH_JITTER_DP * 0.9f).dp.toPx()
        val strokePx = ctx.strokePx(el, isPrimaryShape = true).dp.toPx()
        val inkColor = ctx.baseInkColor(el)
        val washColor = ctx.fillWashColor(el, inkColor)

        val key = SketchPathKey(
            elementId = el.id,
            type = el.type,
            widthInt = w.roundToInt(),
            heightInt = h.roundToInt(),
            roughnessKey = ctx.roughnessKey,
        )
        val fullPath = ctx.pathCache.getOrCreate(key) {
            SketchPathGenerator.buildOvalPath(el.id, w, h, jitterPx)
        }

        translate(left = left, top = top) {
            val washMaxAlpha = if (el.fillColorHex != null) 0.14f else ctx.palette.shapeWashAlpha
            val washAlpha = washMaxAlpha * stage.fillT * ctx.dimFactor
            if (washAlpha > 0.004f) {
                drawPath(
                    path = fullPath,
                    color = washColor.copy(alpha = washAlpha),
                )
            }

            val segment = ctx.pathDrawer.measureSegment(fullPath, stage.outlineEasedT)
            if (segment != null) {
                drawPath(
                    path = segment,
                    color = inkColor.copy(alpha = ctx.dimFactor),
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (el.dashed) DashEffectPrimary else null,
                    ),
                )
            }

            if (ctx.drawPenTip && stage.outlineRawT > 0.01f && stage.outlineRawT < 0.99f) {
                ctx.pathDrawer.segmentTip(fullPath, stage.outlineEasedT)?.let { tip ->
                    drawCalmPenTip(tip, inkColor, strokePx, ctx.palette.surfaceElevated)
                }
            }

            val text = el.text
            if (!text.isNullOrBlank() && stage.labelRawT > 0.005f) {
                val labelColor = lerp(inkColor, ctx.palette.inkMain, if (ctx.palette.isDark) 0.58f else 0.68f)
                    .copy(alpha = ctx.dimFactor)
                drawFittedShapeLabel(
                    text = text,
                    rectSize = Size(w * 0.94f, h * 0.90f),
                    color = labelColor,
                    preferredSp = ctx.shapeLabelBaseSp(el, Size(w, h), density),
                    bold = true,
                    revealT = stage.labelEasedT,
                    textMeasurer = ctx.textMeasurer,
                    offsetX = w * 0.03f,
                    offsetY = h * 0.05f,
                )
            }
        }
    }
}

private class ArrowRenderer : VisualElementRenderer {
    override fun DrawScope.render(
        el: BoardElement,
        stage: ElementStageProgress,
        ctx: ElementRenderContext,
    ) {
        val x1 = ctx.padX + el.x1 * ctx.boardW
        val y1 = ctx.padY + el.y1 * ctx.boardH
        val dx = (el.x2 - el.x1) * ctx.boardW
        val dy = (el.y2 - el.y1) * ctx.boardH
        val isArrow = el.type == ElementType.ARROW

        val jitterPx = (SKETCH_JITTER_DP * 0.85f).dp.toPx()
        val strokePx = ctx.strokePx(el, isPrimaryShape = false).dp.toPx()
        val inkColor = ctx.baseInkColor(el)

        val key = SketchPathKey(
            elementId = el.id,
            type = el.type,
            widthInt = dx.roundToInt(),
            heightInt = dy.roundToInt(),
            roughnessKey = ctx.roughnessKey,
        )
        val shaftPath = ctx.pathCache.getOrCreate(key) {
            SketchPathGenerator.buildLinePath(el.id, dx, dy, jitterPx)
        }

        val shaftT = if (isArrow) stage.arrowShaftT else stage.outlineEasedT

        translate(left = x1, top = y1) {
            val segment = ctx.pathDrawer.measureSegment(shaftPath, shaftT)
            if (segment != null) {
                drawPath(
                    path = segment,
                    color = inkColor.copy(alpha = ctx.dimFactor),
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (el.dashed) DashEffectPrimary else null,
                    ),
                )
            }

            if (isArrow && stage.arrowHeadT > 0.01f) {
                val angle = atan2(dy, dx)
                val wingLen = 9.5.dp.toPx() * stage.arrowHeadT
                val spread = 0.54f
                val lx = dx - wingLen * cos(angle - spread)
                val ly = dy - wingLen * sin(angle - spread)
                val rx = dx - wingLen * cos(angle + spread)
                val ry = dy - wingLen * sin(angle + spread)
                // Draw arrowhead directly with two lightweight lines (zero allocations!)
                drawLine(
                    color = inkColor.copy(alpha = ctx.dimFactor),
                    start = Offset(lx, ly),
                    end = Offset(dx, dy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = inkColor.copy(alpha = ctx.dimFactor),
                    start = Offset(dx, dy),
                    end = Offset(rx, ry),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }

            if (ctx.drawPenTip && stage.outlineRawT > 0.01f && shaftT < 0.99f) {
                ctx.pathDrawer.segmentTip(shaftPath, shaftT)?.let { tip ->
                    drawCalmPenTip(tip, inkColor, strokePx, ctx.palette.surfaceElevated)
                }
            }

            // Optional arrow label (Devanagari-safe left-to-right clipRect)
            val label = el.text
            if (!label.isNullOrBlank() && stage.outlineRawT >= 0.45f) {
                val textT = ((stage.outlineRawT - 0.45f) / 0.55f).coerceIn(0f, 1f)
                val measured = ctx.textMeasurer.measure(
                    text = label,
                    style = TextStyle(
                        color = inkColor.copy(alpha = ctx.dimFactor),
                        fontFamily = BoardFontFamily,
                        fontSize = (el.fontSizeSp ?: (ctx.boardWidthDp * 0.032f).coerceIn(10f, 13.5f)).sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val tx = dx * 0.5f - measured.size.width * 0.5f
                val ty = dy * 0.5f - measured.size.height - 4.dp.toPx()
                val padY = max(measured.size.height * 0.35f, 6.dp.toPx())
                val padX = 4.dp.toPx()
                clipRect(
                    left = tx - padX,
                    top = ty - padY,
                    right = tx + (measured.size.width + padX * 2f) * textT,
                    bottom = ty + measured.size.height + padY,
                ) {
                    drawText(textLayoutResult = measured, topLeft = Offset(tx, ty))
                }
            }
        }
    }
}

private class TextRenderer : VisualElementRenderer {
    override fun DrawScope.render(
        el: BoardElement,
        stage: ElementStageProgress,
        ctx: ElementRenderContext,
    ) {
        val text = el.text.orEmpty()
        if (text.isBlank() || stage.labelRawT <= 0.005f) return

        val baseX = ctx.padX + el.x * ctx.boardW
        val baseY = ctx.padY + el.y * ctx.boardH
        val maxWidthPx = if (el.w > 0.02f) {
            (el.w * ctx.boardW).roundToInt().coerceAtLeast(48)
        } else {
            (ctx.boardW * 0.90f).roundToInt().coerceAtLeast(48)
        }

        val fontSizeSp = ctx.openTextSizeSp(el)
        val inkColor = ctx.baseInkColor(el).copy(alpha = ctx.dimFactor)

        val measured = ctx.textMeasurer.measure(
            text = text,
            style = TextStyle(
                color = inkColor,
                fontFamily = BoardFontFamily,
                fontSize = fontSizeSp.sp,
                fontWeight = if (el.bold) FontWeight.Bold else FontWeight.Normal,
                textAlign = if (el.w > 0.02f) TextAlign.Center else TextAlign.Start,
                lineHeight = (fontSizeSp * 1.28f).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            ),
            constraints = Constraints(maxWidth = maxWidthPx),
        )

        val drawX = if (el.w > 0.02f) {
            baseX + (el.w * ctx.boardW - measured.size.width) * 0.5f
        } else {
            baseX
        }

        // Hindi/Devanagari-safe left-to-right clipRect with generous vertical padding for matras
        val padY = max(fontSizeSp.sp.toPx() * 0.45f, 10.dp.toPx())
        val padX = 6.dp.toPx()
        val revealRight = if (stage.labelEasedT >= 0.999f) {
            drawX + measured.size.width + padX
        } else {
            drawX - padX + (measured.size.width + padX * 2f) * stage.labelEasedT
        }

        clipRect(
            left = drawX - padX,
            top = baseY - padY,
            right = revealRight,
            bottom = baseY + measured.size.height + padY,
        ) {
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(drawX, baseY),
            )
        }
    }
}

private class HighlightRenderer : VisualElementRenderer {
    override fun DrawScope.render(
        el: BoardElement,
        stage: ElementStageProgress,
        ctx: ElementRenderContext,
    ) {
        if (stage.outlineEasedT <= 0.005f) return
        val isUnderline = el.type == ElementType.UNDERLINE
        // Use safe alpha blending (never unlayered BlendMode.Multiply, avoiding GPU black-rect artifacts)
        val rawInk = ctx.baseInkColor(el)
        val drawColor = if (isUnderline) {
            rawInk.copy(alpha = 0.85f * ctx.dimFactor)
        } else {
            val baseHighlight = if (el.colorHex.equals("#4F46E5", ignoreCase = true) ||
                el.colorHex.equals("#2F5D8C", ignoreCase = true)
            ) {
                ctx.palette.highlighter
            } else {
                rawInk
            }
            baseHighlight.copy(alpha = ctx.palette.highlighterAlpha * ctx.dimFactor)
        }

        if (!isUnderline && el.w > 0f && el.h > 0f) {
            val tl = Offset(ctx.padX + el.x * ctx.boardW, ctx.padY + el.y * ctx.boardH)
            val w = (el.w * ctx.boardW * stage.outlineEasedT).coerceAtLeast(1f)
            val h = (el.h * ctx.boardH).coerceAtLeast(10.dp.toPx())
            drawRoundRect(
                color = drawColor,
                topLeft = tl,
                size = Size(w, h),
                cornerRadius = CornerRadius(h * 0.42f, h * 0.42f),
            )
        } else {
            val x1 = ctx.padX + el.x1 * ctx.boardW
            val y1 = ctx.padY + el.y1 * ctx.boardH
            val dx = (el.x2 - el.x1) * ctx.boardW
            val dy = (el.y2 - el.y1) * ctx.boardH
            val key = SketchPathKey(
                elementId = el.id,
                type = el.type,
                widthInt = dx.roundToInt(),
                heightInt = dy.roundToInt(),
                roughnessKey = ctx.roughnessKey,
            )
            val linePath = ctx.pathCache.getOrCreate(key) {
                SketchPathGenerator.buildLinePath(el.id, dx, dy, (SKETCH_JITTER_DP * 0.65f).dp.toPx())
            }
            val strokePx = if (isUnderline) {
                ctx.strokePx(el, isPrimaryShape = false).dp.toPx()
            } else {
                9.dp.toPx()
            }
            translate(left = x1, top = y1) {
                ctx.pathDrawer.measureSegment(linePath, stage.outlineEasedT)?.let { seg ->
                    drawPath(
                        path = seg,
                        color = drawColor,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

private class FreehandPathRenderer : VisualElementRenderer {
    override fun DrawScope.render(
        el: BoardElement,
        stage: ElementStageProgress,
        ctx: ElementRenderContext,
    ) {
        if (el.points.size < 2 || stage.outlineEasedT <= 0.005f) return
        val strokePx = ctx.strokePx(el, isPrimaryShape = false).dp.toPx()
        val inkColor = ctx.baseInkColor(el)
        val key = SketchPathKey(
            elementId = el.id,
            type = ElementType.PATH,
            widthInt = ctx.boardW.roundToInt(),
            heightInt = ctx.boardH.roundToInt(),
            roughnessKey = ctx.roughnessKey,
            extraHash = el.points.hashCode(),
        )
        val fullPath = ctx.pathCache.getOrCreate(key) {
            SketchPathGenerator.buildFreehandPath(
                elementId = el.id,
                points = el.points,
                boardWidthPx = ctx.boardW,
                boardHeightPx = ctx.boardH,
                jitterPx = SKETCH_JITTER_DP.dp.toPx(),
            )
        }

        translate(left = ctx.padX, top = ctx.padY) {
            ctx.pathDrawer.measureSegment(fullPath, stage.outlineEasedT)?.let { seg ->
                drawPath(
                    path = seg,
                    color = inkColor.copy(alpha = ctx.dimFactor),
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (el.dashed) DashEffectPrimary else null,
                    ),
                )
            }
            if (ctx.drawPenTip && stage.outlineRawT > 0.01f && stage.outlineRawT < 0.99f) {
                ctx.pathDrawer.segmentTip(fullPath, stage.outlineEasedT)?.let { tip ->
                    drawCalmPenTip(tip, inkColor, strokePx, ctx.palette.surfaceElevated)
                }
            }
        }
    }
}

private class ImageRenderer : VisualElementRenderer {
    override fun DrawScope.render(
        el: BoardElement,
        stage: ElementStageProgress,
        ctx: ElementRenderContext,
    ) {
        if (stage.outlineEasedT <= 0.005f) return
        val left = ctx.padX + el.x * ctx.boardW
        val top = ctx.padY + el.y * ctx.boardH
        val boxW = (el.w * ctx.boardW).coerceAtLeast(24f)
        val boxH = (el.h * ctx.boardH).coerceAtLeast(24f)
        val cornerPx = 10.dp.toPx()
        val corner = CornerRadius(cornerPx, cornerPx)
        val effectiveAlpha = stage.outlineEasedT * ctx.dimFactor
        val inkColor = ctx.baseInkColor(el)
        val bitmap = ctx.loadedImage

        if (bitmap == null) {
            drawRoundRect(
                color = inkColor.copy(alpha = ctx.palette.shapeWashAlpha * effectiveAlpha),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                cornerRadius = corner,
            )
            drawRoundRect(
                color = inkColor.copy(alpha = 0.55f * effectiveAlpha),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                cornerRadius = corner,
                style = Stroke(width = 1.6.dp.toPx(), pathEffect = DashEffectPlaceholder),
            )
            val label = el.imagePath?.substringAfterLast('/')?.let { "Image: $it" } ?: "Image missing"
            translate(left = left, top = top) {
                drawFittedShapeLabel(
                    text = label,
                    rectSize = Size(boxW, boxH),
                    color = inkColor.copy(alpha = 0.85f * effectiveAlpha),
                    preferredSp = 11f,
                    bold = false,
                    revealT = 1f,
                    textMeasurer = ctx.textMeasurer,
                )
            }
            return
        }

        // Aspect-fit inside box; on Matte Slate, wrap white-background NCERT diagrams on a subtle Warm Paper card
        val cardPad = if (ctx.palette.isDark) min(boxW, boxH).coerceAtLeast(1f).let { (it * 0.045f).coerceIn(4.dp.toPx(), 10.dp.toPx()) } else 0f
        val innerW = (boxW - cardPad * 2f).coerceAtLeast(1f)
        val innerH = (boxH - cardPad * 2f).coerceAtLeast(1f)
        val aspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
        val boxAspect = innerW / innerH
        val drawW: Float
        val drawH: Float
        if (aspect > boxAspect) {
            drawW = innerW
            drawH = innerW / aspect
        } else {
            drawH = innerH
            drawW = innerH * aspect
        }
        val imgLeft = left + cardPad + (innerW - drawW) * 0.5f
        val imgTop = top + cardPad + (innerH - drawH) * 0.5f

        if (ctx.palette.isDark) {
            val cardLeft = imgLeft - cardPad
            val cardTop = imgTop - cardPad
            val cardW = drawW + cardPad * 2f
            val cardH = drawH + cardPad * 2f
            drawRoundRect(
                color = ctx.palette.imageCardBg.copy(alpha = effectiveAlpha),
                topLeft = Offset(cardLeft, cardTop),
                size = Size(cardW, cardH),
                cornerRadius = corner,
            )
            drawRoundRect(
                color = ctx.palette.imageCardBorder.copy(alpha = 0.85f * effectiveAlpha),
                topLeft = Offset(cardLeft, cardTop),
                size = Size(cardW, cardH),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        drawImage(
            image = bitmap,
            dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt()),
            dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
            alpha = effectiveAlpha,
        )
    }
}

private data class FloatQuad(val a: Float, val b: Float, val c: Float, val d: Float)

private fun DrawScope.drawCalmPenTip(
    point: Offset,
    inkColor: Color,
    strokePx: Float,
    surfaceColor: Color,
) {
    // Calm solid marker nib indicator (zero neon glow halo)
    drawCircle(
        color = surfaceColor,
        radius = strokePx * 1.15f,
        center = point,
    )
    drawCircle(
        color = inkColor,
        radius = strokePx * 0.72f,
        center = point,
    )
}

private fun DrawScope.drawFittedShapeLabel(
    text: String,
    rectSize: Size,
    color: Color,
    preferredSp: Float,
    bold: Boolean,
    revealT: Float,
    textMeasurer: TextMeasurer,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
) {
    val padX = (rectSize.width * 0.09f).coerceIn(5.dp.toPx(), 16.dp.toPx())
    val padY = (rectSize.height * 0.09f).coerceIn(4.dp.toPx(), 12.dp.toPx())
    val availW = (rectSize.width - padX * 2f).roundToInt().coerceAtLeast(24)
    val availH = (rectSize.height - padY * 2f).coerceAtLeast(14f)

    var candidateSp = preferredSp
    var measured = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = color,
            fontFamily = BoardFontFamily,
            fontSize = candidateSp.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            lineHeight = (candidateSp * 1.22f).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        ),
        constraints = Constraints(maxWidth = availW),
    )

    while (measured.size.height > availH && candidateSp > 8.5f) {
        candidateSp -= 1.0f
        measured = textMeasurer.measure(
            text = text,
            style = TextStyle(
                color = color,
                fontFamily = BoardFontFamily,
                fontSize = candidateSp.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                lineHeight = (candidateSp * 1.20f).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            ),
            constraints = Constraints(maxWidth = availW),
        )
    }

    val tx = offsetX + (rectSize.width - measured.size.width) * 0.5f
    val ty = offsetY + (rectSize.height - measured.size.height) * 0.5f

    if (revealT >= 0.999f) {
        drawText(textLayoutResult = measured, topLeft = Offset(tx, ty))
        return
    }

    // Hindi/Devanagari-safe left-to-right clipRect reveal with generous vertical padding for matras
    val matraPadY = max(candidateSp.sp.toPx() * 0.45f, 10.dp.toPx())
    val clipPadX = 4.dp.toPx()
    val revealRight = tx - clipPadX + (measured.size.width + clipPadX * 2f) * revealT
    clipRect(
        left = tx - clipPadX,
        top = ty - matraPadY,
        right = revealRight,
        bottom = ty + measured.size.height + matraPadY,
    ) {
        drawText(textLayoutResult = measured, topLeft = Offset(tx, ty))
    }
}
