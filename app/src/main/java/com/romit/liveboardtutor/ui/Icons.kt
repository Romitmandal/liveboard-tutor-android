package com.romit.liveboardtutor.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Hand-crafted minimal vector icons so we avoid pulling the ~15 MB material-icons-extended artifact.
 */
object AppIcons {
    val Play: ImageVector by lazy {
        ImageVector.Builder("Play", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7.5f, 5.2f)
                lineTo(19f, 12f)
                lineTo(7.5f, 18.8f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder("Pause", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.5f, 5f); lineTo(10.5f, 5f); lineTo(10.5f, 19f); lineTo(6.5f, 19f); close()
                moveTo(13.5f, 5f); lineTo(17.5f, 5f); lineTo(17.5f, 19f); lineTo(13.5f, 19f); close()
            }
        }.build()
    }

    val SkipPrev: ImageVector by lazy {
        ImageVector.Builder("SkipPrev", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 6f); lineTo(8.3f, 6f); lineTo(8.3f, 18f); lineTo(6f, 18f); close()
                moveTo(18f, 6f); lineTo(9.5f, 12f); lineTo(18f, 18f); close()
            }
        }.build()
    }

    val SkipNext: ImageVector by lazy {
        ImageVector.Builder("SkipNext", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(15.7f, 6f); lineTo(18f, 6f); lineTo(18f, 18f); lineTo(15.7f, 18f); close()
                moveTo(6f, 6f); lineTo(14.5f, 12f); lineTo(6f, 18f); close()
            }
        }.build()
    }

    val Replay: ImageVector by lazy {
        strokeIcon("Replay") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 12f)
                arcTo(7.5f, 7.5f, 0f, true, true, 7.2f, 17.8f)
                moveTo(4.5f, 7f)
                lineTo(4.5f, 12f)
                lineTo(9.5f, 12f)
            }
        }
    }

    val Lessons: ImageVector by lazy {
        strokeIcon("Lessons") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6.5f); lineTo(20f, 6.5f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17.5f); lineTo(14f, 17.5f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 7f); lineTo(14f, 7f)
                moveTo(18f, 7f); lineTo(20f, 7f)
                moveTo(4f, 12f); lineTo(8f, 12f)
                moveTo(12f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17f); lineTo(15f, 17f)
                moveTo(19f, 17f); lineTo(20f, 17f)
            }
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f) {
                moveTo(16f, 5f); arcTo(2f, 2f, 0f, true, true, 15.99f, 5f); close()
                moveTo(10f, 10f); arcTo(2f, 2f, 0f, true, true, 9.99f, 10f); close()
                moveTo(17f, 15f); arcTo(2f, 2f, 0f, true, true, 16.99f, 15f); close()
            }
        }
    }

    val Sun: ImageVector by lazy {
        strokeIcon("Sun") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 8f); arcTo(4f, 4f, 0f, true, true, 11.99f, 8f); close()
                moveTo(12f, 3f); lineTo(12f, 5f)
                moveTo(12f, 19f); lineTo(12f, 21f)
                moveTo(3f, 12f); lineTo(5f, 12f)
                moveTo(19f, 12f); lineTo(21f, 12f)
                moveTo(5.6f, 5.6f); lineTo(7.1f, 7.1f)
                moveTo(16.9f, 16.9f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(16.9f, 7.1f)
                moveTo(7.1f, 16.9f); lineTo(5.6f, 18.4f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        strokeIcon("Moon") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20f, 14.2f)
                arcTo(8.2f, 8.2f, 0f, true, true, 9.8f, 4f)
                arcTo(6.4f, 6.4f, 0f, false, false, 20f, 14.2f)
                close()
            }
        }
    }

    val AutoTheme: ImageVector by lazy {
        strokeIcon("AutoTheme") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f); arcTo(8f, 8f, 0f, true, true, 11.99f, 4f); close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 4.5f)
                arcTo(7.5f, 7.5f, 0f, false, true, 12f, 19.5f)
                close()
            }
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 7f); lineTo(19f, 7f)
                moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f)
                moveTo(7f, 7f); lineTo(8f, 19.5f); lineTo(16f, 19.5f); lineTo(17f, 7f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 9f); lineTo(19f, 9f); lineTo(19f, 19f); lineTo(9f, 19f); close()
                moveTo(5f, 15f); lineTo(5f, 5f); lineTo(15f, 5f)
            }
        }
    }

    val ZoomReset: ImageVector by lazy {
        strokeIcon("ZoomReset") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 9f); lineTo(4f, 4f); lineTo(9f, 4f)
                moveTo(20f, 9f); lineTo(20f, 4f); lineTo(15f, 4f)
                moveTo(4f, 15f); lineTo(4f, 20f); lineTo(9f, 20f)
                moveTo(20f, 15f); lineTo(20f, 20f); lineTo(15f, 20f)
            }
        }
    }

    val Fullscreen: ImageVector by lazy {
        strokeIcon("Fullscreen") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 9f); lineTo(4f, 4f); lineTo(9f, 4f)
                moveTo(20f, 9f); lineTo(20f, 4f); lineTo(15f, 4f)
                moveTo(4f, 15f); lineTo(4f, 20f); lineTo(9f, 20f)
                moveTo(20f, 15f); lineTo(20f, 20f); lineTo(15f, 20f)
            }
        }
    }

    val ExitFullscreen: ImageVector by lazy {
        strokeIcon("ExitFullscreen") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 4f); lineTo(9f, 9f); lineTo(4f, 9f)
                moveTo(15f, 4f); lineTo(15f, 9f); lineTo(20f, 9f)
                moveTo(9f, 20f); lineTo(9f, 15f); lineTo(4f, 15f)
                moveTo(15f, 20f); lineTo(15f, 15f); lineTo(20f, 15f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 9.5f); lineTo(12f, 15.5f); lineTo(18f, 9.5f)
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        strokeIcon("ChevronUp") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 14.5f); lineTo(12f, 8.5f); lineTo(18f, 14.5f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        strokeIcon("Folder") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 7f)
                lineTo(3.5f, 17.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 5f, 19f)
                lineTo(19f, 19f)
                arcTo(1.5f, 1.5f, 0f, false, false, 20.5f, 17.5f)
                lineTo(20.5f, 9f)
                arcTo(1.5f, 1.5f, 0f, false, false, 19f, 7.5f)
                lineTo(11.5f, 7.5f)
                lineTo(9.5f, 5.5f)
                lineTo(5f, 5.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 3.5f, 7f)
                close()
            }
        }
    }

    private fun strokeIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()
}
