package com.romit.liveboardtutor.ui.canvas

import android.graphics.PathMeasure
import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import com.romit.liveboardtutor.data.ElementType
import com.romit.liveboardtutor.data.NormalizedPoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Deterministic lightweight RNG (xorshift64*) seeded strictly from element.id.hashCode()
 * so hand-drawn strokes NEVER shimmer, flicker, or wobble frame-to-frame.
 */
private class SeededRng(seed: Long) {
    private var state: Long = if (seed == 0L) 0x9E3779B97F4A7C15UL.toLong() else seed

    fun nextFloat(): Float {
        var x = state
        x = x xor (x ushr 12)
        x = x xor (x shl 25)
        x = x xor (x ushr 27)
        state = x
        val positive = (x * 0x2545F4914F6CDD1DUL.toLong()) ushr 40
        return (positive and 0xFFFFFFL).toFloat() / 0x1000000L.toFloat()
    }

    fun nextSigned(): Float = nextFloat() * 2f - 1f
}

/**
 * Pure Kotlin hand-drawn path builder (~1.0–1.8 dp subtle bowing/jitter, zero external libraries).
 * All shapes are generated in local element coordinates so pan & zoom reuse cached paths cleanly.
 */
object SketchPathGenerator {

    /**
     * Rounded rectangle drawn continuously top -> right -> bottom -> left with subtle bowing.
     */
    fun buildBoxPath(
        elementId: String,
        widthPx: Float,
        heightPx: Float,
        cornerRadiusPx: Float,
        jitterPx: Float,
    ): Path {
        val rng = SeededRng(elementId.hashCode().toLong() * 31L + 11L)
        val w = widthPx.coerceAtLeast(8f)
        val h = heightPx.coerceAtLeast(8f)
        val r = cornerRadiusPx.coerceIn(2f, min(w, h) * 0.32f)
        val j = jitterPx.coerceIn(0f, min(w, h) * 0.06f)

        val path = Path()
        val startX = r + rng.nextSigned() * j * 0.3f
        val startY = rng.nextSigned() * j * 0.3f
        path.moveTo(startX, startY)

        // Top edge (left -> right)
        val topEndX = w - r + rng.nextSigned() * j * 0.3f
        val topEndY = rng.nextSigned() * j * 0.3f
        val topMidX = w * 0.5f + rng.nextSigned() * j * 0.8f
        val topMidY = rng.nextSigned() * j
        path.quadraticTo(topMidX, topMidY, topEndX, topEndY)

        // Top-right corner
        path.quadraticTo(w + rng.nextSigned() * j * 0.35f, rng.nextSigned() * j * 0.35f, w, r)

        // Right edge (top -> bottom)
        val rightEndY = h - r + rng.nextSigned() * j * 0.3f
        val rightMidX = w + rng.nextSigned() * j
        val rightMidY = h * 0.5f + rng.nextSigned() * j * 0.8f
        path.quadraticTo(rightMidX, rightMidY, w + rng.nextSigned() * j * 0.3f, rightEndY)

        // Bottom-right corner
        path.quadraticTo(w + rng.nextSigned() * j * 0.35f, h + rng.nextSigned() * j * 0.35f, w - r, h)

        // Bottom edge (right -> left)
        val botEndX = r + rng.nextSigned() * j * 0.3f
        val botMidX = w * 0.5f + rng.nextSigned() * j * 0.8f
        val botMidY = h + rng.nextSigned() * j
        path.quadraticTo(botMidX, botMidY, botEndX, h + rng.nextSigned() * j * 0.3f)

        // Bottom-left corner
        path.quadraticTo(rng.nextSigned() * j * 0.35f, h + rng.nextSigned() * j * 0.35f, 0f, h - r)

        // Left edge (bottom -> top)
        val leftMidX = rng.nextSigned() * j
        val leftMidY = h * 0.5f + rng.nextSigned() * j * 0.8f
        path.quadraticTo(leftMidX, leftMidY, rng.nextSigned() * j * 0.3f, r)

        // Top-left corner back to start
        path.quadraticTo(rng.nextSigned() * j * 0.35f, rng.nextSigned() * j * 0.35f, startX, startY)
        return path
    }

    /**
     * Smooth hand-drawn circle or oval in local coordinates (0..widthPx, 0..heightPx).
     */
    fun buildOvalPath(
        elementId: String,
        widthPx: Float,
        heightPx: Float,
        jitterPx: Float,
    ): Path {
        val rng = SeededRng(elementId.hashCode().toLong() * 31L + 23L)
        val rx = (widthPx * 0.5f).coerceAtLeast(4f)
        val ry = (heightPx * 0.5f).coerceAtLeast(4f)
        val j = jitterPx.coerceIn(0f, min(rx, ry) * 0.08f)
        val steps = 18

        val pts = Array(steps) { i ->
            val theta = -PI / 2.0 + (2.0 * PI * i / steps)
            val radJitter = rng.nextSigned() * j * 0.72f
            Offset(
                x = rx + (rx + radJitter) * cos(theta).toFloat(),
                y = ry + (ry + radJitter) * sin(theta).toFloat(),
            )
        }

        val path = Path()
        val firstMid = Offset((pts[steps - 1].x + pts[0].x) * 0.5f, (pts[steps - 1].y + pts[0].y) * 0.5f)
        path.moveTo(firstMid.x, firstMid.y)
        for (i in 0 until steps) {
            val cur = pts[i]
            val next = pts[(i + 1) % steps]
            val midX = (cur.x + next.x) * 0.5f
            val midY = (cur.y + next.y) * 0.5f
            path.quadraticTo(cur.x, cur.y, midX, midY)
        }
        return path
    }

    /**
     * Gently bowed quadratic Bézier line/arrow shaft from (0, 0) to (dx, dy).
     */
    fun buildLinePath(
        elementId: String,
        dx: Float,
        dy: Float,
        jitterPx: Float,
    ): Path {
        val rng = SeededRng(elementId.hashCode().toLong() * 31L + 37L)
        val len = hypot(dx, dy)
        val path = Path()
        path.moveTo(0f, 0f)
        if (len < 1f) {
            path.lineTo(dx, dy)
            return path
        }
        val nx = -dy / len
        val ny = dx / len
        val bowAmp = jitterPx.coerceIn(0f, len * 0.045f) * 1.15f
        val midOffset = rng.nextSigned() * bowAmp
        val alongFrac = 0.5f + rng.nextSigned() * 0.08f
        val ctrlX = dx * alongFrac + nx * midOffset
        val ctrlY = dy * alongFrac + ny * midOffset
        path.quadraticTo(ctrlX, ctrlY, dx, dy)
        return path
    }

    /**
     * Smooth freehand polyline converted to quadratic midpoint curves with minimal jitter.
     */
    fun buildFreehandPath(
        elementId: String,
        points: List<NormalizedPoint>,
        boardWidthPx: Float,
        boardHeightPx: Float,
        jitterPx: Float,
    ): Path {
        val path = Path()
        if (points.size < 2) return path
        val rng = SeededRng(elementId.hashCode().toLong() * 31L + 53L)
        val j = jitterPx * 0.35f
        val first = points[0]
        path.moveTo(first.x * boardWidthPx, first.y * boardHeightPx)
        for (i in 1 until points.lastIndex) {
            val cur = points[i]
            val next = points[i + 1]
            val cx = cur.x * boardWidthPx + rng.nextSigned() * j
            val cy = cur.y * boardHeightPx + rng.nextSigned() * j
            val mx = (cur.x + next.x) * 0.5f * boardWidthPx
            val my = (cur.y + next.y) * 0.5f * boardHeightPx
            path.quadraticTo(cx, cy, mx, my)
        }
        val last = points.last()
        path.lineTo(last.x * boardWidthPx, last.y * boardHeightPx)
        return path
    }
}

data class SketchPathKey(
    val elementId: String,
    val type: ElementType,
    val widthInt: Int,
    val heightInt: Int,
    val roughnessKey: Int,
    val extraHash: Int = 0,
)

/**
 * Bounded per-canvas LRU cache for generated hand-drawn Path instances.
 * Prevents any path regeneration during frame animations, panning, or zooming.
 */
class SketchPathCache(maxEntries: Int = 128) {
    private val cache = LruCache<SketchPathKey, Path>(maxEntries)

    fun getOrCreate(key: SketchPathKey, builder: () -> Path): Path {
        cache.get(key)?.let { return it }
        val built = builder()
        cache.put(key, built)
        return built
    }

    fun clear() {
        cache.evictAll()
    }
}

/**
 * Single reused PathMeasure + partial Path + tangent buffer so progressive stroke drawing
 * allocates zero Path/PathMeasure/FloatArray objects per frame.
 */
class ReusablePathDrawer {
    private val pathMeasure = PathMeasure()
    private val partialAndroidPath = android.graphics.Path()
    private val partialComposePath: Path = partialAndroidPath.asComposePath()
    private val posTanBuffer = FloatArray(2)

    fun measureSegment(fullPath: Path, progress: Float): Path? {
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped <= 0.001f) return null
        if (clamped >= 0.999f) return fullPath

        pathMeasure.setPath(fullPath.asAndroidPath(), false)
        val totalLen = pathMeasure.length
        if (totalLen <= 0.1f) return null
        val stopDist = totalLen * clamped
        if (stopDist <= 0.2f) return null

        partialAndroidPath.rewind()
        pathMeasure.getSegment(0f, stopDist, partialAndroidPath, true)
        return partialComposePath
    }

    fun segmentTip(fullPath: Path, progress: Float): Offset? {
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped <= 0.001f || clamped >= 0.999f) return null
        pathMeasure.setPath(fullPath.asAndroidPath(), false)
        val totalLen = pathMeasure.length
        if (totalLen <= 0.1f) return null
        return if (pathMeasure.getPosTan(totalLen * clamped, posTanBuffer, null)) {
            Offset(posTanBuffer[0], posTanBuffer[1])
        } else {
            null
        }
    }
}
