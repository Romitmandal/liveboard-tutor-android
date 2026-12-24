package com.romit.liveboardtutor.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.hypot

/**
 * Auto-hide delay (ms) for minimal floating controls while playing in Full-Screen Mode.
 */
const val FULLSCREEN_CONTROLS_TIMEOUT_MS: Long = 3_000L

/**
 * Safely unwraps a [Context] to locate the hosting [Activity], or null in previews/non-activity contexts.
 */
fun findActivity(context: Context): Activity? {
    var current: Context? = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * Manages immersive system-bar visibility cleanly using [WindowInsetsControllerCompat].
 * - Entering full-screen hides status + navigation bars with transient swipe-to-reveal.
 * - Gracefully handles Android split-screen/multi-window without crashing even if the OS keeps bars visible.
 * - Always restores system bars on exit and on [DisposableEffect] dispose.
 * - Updates light/dark system-bar icon appearance independently so live theme switches never flicker bars.
 */
@Composable
fun FullscreenSystemBarsEffect(
    isFullscreen: Boolean,
    darkTheme: Boolean,
) {
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    SideEffect {
        val window = findActivity(view.context)?.window ?: return@SideEffect
        runCatching {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    DisposableEffect(view, lifecycleOwner, isFullscreen) {
        val window = findActivity(view.context)?.window
        fun applyBars() {
            if (window == null) return
            runCatching {
                val controller = WindowCompat.getInsetsController(window, view)
                if (isFullscreen) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
        applyBars()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && isFullscreen) {
                applyBars()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isFullscreen && window != null) {
                runCatching {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }
}

/**
 * Disambiguated Full-Screen gesture detector that cooperates cleanly with:
 * - Floating button clicks (ignored via `requireUnconsumed = true` / consumed check)
 * - Vertical 1-finger notebook scrolling (cancelled on move > touchSlop or consumption)
 * - 2-finger pinch/pan on diagrams or legacy canvas (cancelled immediately when pointer count > 1)
 *
 * Gestures supported:
 * - Single tap on blank area -> [onSingleTap]
 * - Double-tap left ~25% -> [onDoubleTapLeft]
 * - Double-tap right ~25% -> [onDoubleTapRight]
 * - Double-tap center ~50% -> [onDoubleTapCenter]
 * - Long-press -> [onLongPress]
 */
@Composable
fun Modifier.fullscreenGestures(
    enabled: Boolean,
    onSingleTap: () -> Unit,
    onDoubleTapLeft: () -> Unit,
    onDoubleTapRight: () -> Unit,
    onDoubleTapCenter: () -> Unit,
    onLongPress: () -> Unit,
): Modifier {
    val latestSingleTap by rememberUpdatedState(onSingleTap)
    val latestDoubleLeft by rememberUpdatedState(onDoubleTapLeft)
    val latestDoubleRight by rememberUpdatedState(onDoubleTapRight)
    val latestDoubleCenter by rememberUpdatedState(onDoubleTapCenter)
    val latestLongPress by rememberUpdatedState(onLongPress)

    if (!enabled) return this

    return this.pointerInput(Unit) {
        val touchSlop = viewConfiguration.touchSlop
        val doubleTapMaxDistPx = 72.dp.toPx()
        val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
        val doubleTapTimeoutMs = viewConfiguration.doubleTapTimeoutMillis

        awaitEachGesture {
            val firstDown = awaitFirstDown(requireUnconsumed = true)
            val firstPos = firstDown.position
            val firstResult = awaitSinglePointerUpOrLongPress(
                pointerId = firstDown.id,
                startPos = firstPos,
                touchSlop = touchSlop,
                longPressTimeoutMs = longPressTimeoutMs,
            )

            when (firstResult) {
                TapOutcome.CANCELLED -> {
                    waitForAllPointersUp()
                    return@awaitEachGesture
                }

                TapOutcome.LONG_PRESS -> {
                    latestLongPress()
                    waitForAllPointersUp()
                    return@awaitEachGesture
                }

                TapOutcome.UP -> Unit
            }

            // Wait briefly for a potential second tap (use requireUnconsumed=false so tapping a
            // floating button right after a blank tap cancels the pending toggle instead of hiding UI).
            val secondDown = withTimeoutOrNull(doubleTapTimeoutMs) {
                awaitFirstDown(requireUnconsumed = false)
            }

            if (secondDown == null) {
                latestSingleTap()
                return@awaitEachGesture
            }

            if (secondDown.isConsumed) {
                waitForAllPointersUp()
                return@awaitEachGesture
            }

            val secondPos = secondDown.position
            val dist = hypot(secondPos.x - firstPos.x, secondPos.y - firstPos.y)
            if (dist > doubleTapMaxDistPx) {
                // Wait until the distant pointer finishes before firing so a scroll-after-tap never flickers controls
                val distantResult = awaitSinglePointerUpOrLongPress(
                    pointerId = secondDown.id,
                    startPos = secondPos,
                    touchSlop = touchSlop,
                    longPressTimeoutMs = longPressTimeoutMs,
                )
                when (distantResult) {
                    TapOutcome.UP -> latestSingleTap()
                    TapOutcome.LONG_PRESS -> {
                        latestLongPress()
                        waitForAllPointersUp()
                    }
                    TapOutcome.CANCELLED -> waitForAllPointersUp()
                }
                return@awaitEachGesture
            }

            val secondResult = awaitSinglePointerUpOrLongPress(
                pointerId = secondDown.id,
                startPos = secondPos,
                touchSlop = touchSlop,
                longPressTimeoutMs = longPressTimeoutMs,
            )

            when (secondResult) {
                TapOutcome.UP -> {
                    val widthF = size.width.toFloat().coerceAtLeast(1f)
                    when {
                        secondPos.x < widthF * 0.25f -> latestDoubleLeft()
                        secondPos.x > widthF * 0.75f -> latestDoubleRight()
                        else -> latestDoubleCenter()
                    }
                }
                TapOutcome.LONG_PRESS -> {
                    latestLongPress()
                    waitForAllPointersUp()
                }
                TapOutcome.CANCELLED -> waitForAllPointersUp()
            }
        }
    }
}

private enum class TapOutcome {
    UP,
    LONG_PRESS,
    CANCELLED,
}

private suspend fun AwaitPointerEventScope.awaitSinglePointerUpOrLongPress(
    pointerId: PointerId,
    startPos: Offset,
    touchSlop: Float,
    longPressTimeoutMs: Long,
): TapOutcome {
    val result = withTimeoutOrNull(longPressTimeoutMs) {
        while (true) {
            val event = awaitPointerEvent()
            // Cancel immediately if a second finger touches down (pinch/pan gesture)
            if (event.changes.count { it.pressed } > 1) {
                return@withTimeoutOrNull TapOutcome.CANCELLED
            }
            val change = event.changes.firstOrNull { it.id == pointerId }
                ?: return@withTimeoutOrNull TapOutcome.CANCELLED
            if (change.changedToUpIgnoreConsumed()) {
                return@withTimeoutOrNull if (change.isConsumed) TapOutcome.CANCELLED else TapOutcome.UP
            }
            if (change.isConsumed) {
                return@withTimeoutOrNull TapOutcome.CANCELLED
            }
            val moved = hypot(change.position.x - startPos.x, change.position.y - startPos.y)
            if (moved > touchSlop) {
                return@withTimeoutOrNull TapOutcome.CANCELLED
            }
        }
        @Suppress("UNREACHABLE_CODE")
        TapOutcome.CANCELLED
    }
    return result ?: TapOutcome.LONG_PRESS
}

private suspend fun AwaitPointerEventScope.waitForAllPointersUp() {
    while (currentEvent.changes.any { it.pressed }) {
        val event = awaitPointerEvent()
        if (event.changes.none { it.pressed }) break
    }
}
