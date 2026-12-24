package com.romit.liveboardtutor.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.romit.liveboardtutor.R
import android.graphics.Color as AndroidColor

/**
 * Bundled offline fonts:
 * - Kalam (Regular + Bold): Latin + Devanagari teacher-handwriting font for board labels/annotations.
 * - Atkinson Hyperlegible (Regular + Bold): high-legibility font for live karaoke captions and UI controls.
 */
val BoardFontFamily = FontFamily(
    Font(R.font.kalam_regular, FontWeight.Normal),
    Font(R.font.kalam_bold, FontWeight.Bold),
)

val UiFontFamily = FontFamily(
    Font(R.font.atkinson_hyperlegible_regular, FontWeight.Normal),
    Font(R.font.atkinson_hyperlegible_bold, FontWeight.Bold),
)

@Immutable
data class BoardPalette(
    val isDark: Boolean,
    val canvasBackground: Color,
    val surfaceElevated: Color,
    val inkMain: Color,
    val inkSecondary: Color,
    val accentBlue: Color,
    val successGreen: Color,
    val warningTerracotta: Color,
    val divider: Color,
    val highlighter: Color,
    val highlighterAlpha: Float,
    val dotGrid: Color,
    val shapeWashAlpha: Float,
    val imageCardBg: Color,
    val imageCardBorder: Color,
    val warnStatus: Color,
    val doubtActiveBg: Color,
    val doubtActiveText: Color,
    val doubtChipBg: Color,
    val doubtChipBorder: Color,
    val notebookRuleLine: Color,
    val notebookMarginLine: Color,
    val notebookGrainTint: Color,
    val notebookExamBar: Color,
    val notebookExamBg: Color,
    val notebookBullet: Color,
)

/**
 * Warm Paper (Default classroom light theme — anti-LED, calm warm ivory).
 */
val WarmPaperPalette = BoardPalette(
    isDark = false,
    canvasBackground = Color(0xFFFAF7F0),
    surfaceElevated = Color(0xFFFFFEFA),
    inkMain = Color(0xFF2D2D2D),
    inkSecondary = Color(0xFF6E6D66),
    accentBlue = Color(0xFF2F5D8C),
    successGreen = Color(0xFF3F7554),
    warningTerracotta = Color(0xFFB04A3C),
    divider = Color(0xFFE5E0D5),
    highlighter = Color(0xFFF2CC52),
    highlighterAlpha = 0.35f,
    dotGrid = Color(0xFFE5E0D5),
    shapeWashAlpha = 0.08f,
    imageCardBg = Color(0xFFFAF7F0),
    imageCardBorder = Color(0xFFE5E0D5),
    warnStatus = Color(0xFFA67C2E),
    doubtActiveBg = Color(0xFFB04A3C),
    doubtActiveText = Color(0xFFFFFEFA),
    doubtChipBg = Color(0xFFF2CC52).copy(alpha = 0.24f),
    doubtChipBorder = Color(0xFFB04A3C).copy(alpha = 0.55f),
    notebookRuleLine = Color(0xFFEAE5D9),
    notebookMarginLine = Color(0xFFE8C9BE),
    notebookGrainTint = Color(0xFF7A6E5C),
    notebookExamBar = Color(0xFFB04A3C),
    notebookExamBg = Color(0xFFF6ECE6),
    notebookBullet = Color(0xFF2F5D8C),
)

/**
 * Matte Slate (Dark classroom theme — anti-LED, calm low-glare slate).
 */
val MatteSlatePalette = BoardPalette(
    isDark = true,
    canvasBackground = Color(0xFF242B2E),
    surfaceElevated = Color(0xFF2E373B),
    inkMain = Color(0xFFE8E5DC),
    inkSecondary = Color(0xFFA6B0B5),
    accentBlue = Color(0xFF93B7D1),
    successGreen = Color(0xFFA3C4A5),
    warningTerracotta = Color(0xFFE29C89),
    divider = Color(0xFF39434B),
    highlighter = Color(0xFFD9BE6A),
    highlighterAlpha = 0.25f,
    dotGrid = Color(0xFF39434B),
    shapeWashAlpha = 0.09f,
    imageCardBg = Color(0xFFFAF7F0),
    imageCardBorder = Color(0xFFE5E0D5),
    warnStatus = Color(0xFFD9BE6A),
    doubtActiveBg = Color(0xFFE29C89),
    doubtActiveText = Color(0xFF242B2E),
    doubtChipBg = Color(0xFFD9BE6A).copy(alpha = 0.20f),
    doubtChipBorder = Color(0xFFE29C89).copy(alpha = 0.60f),
    notebookRuleLine = Color(0xFF323C40),
    notebookMarginLine = Color(0xFF4A3E3B),
    notebookGrainTint = Color(0xFFD2D8DC),
    notebookExamBar = Color(0xFFE29C89),
    notebookExamBg = Color(0xFF322B2A),
    notebookBullet = Color(0xFF93B7D1),
)

val LocalBoardPalette = staticCompositionLocalOf { WarmPaperPalette }

/**
 * Softly harmonizes legacy neon/oversaturated hex colors (e.g. #FF00FF, #00FF00, #EF4444, #38BDF8)
 * so saved v1.0.0–v1.2.0 lessons look calm and legible on both Warm Paper and Matte Slate.
 * Native matte palette colors pass through almost unchanged.
 */
fun harmonizeElementColor(raw: Color, palette: BoardPalette): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(raw.toArgb(), hsv)
    val hue = hsv[0]
    var sat = hsv[1]
    var value = hsv[2]

    // Neutrals: snap ultra-dark or ultra-light grays cleanly toward readable ink
    if (sat < 0.12f) {
        return when {
            !palette.isDark && value > 0.72f -> palette.inkSecondary
            palette.isDark && value < 0.42f -> palette.inkMain
            else -> raw
        }
    }

    if (!palette.isDark) {
        // Warm Paper: calm down high saturation and prevent overly bright neon ink on cream paper
        if (sat > 0.58f) {
            sat = 0.42f + (sat - 0.58f) * 0.28f
        }
        val maxVal = when (hue) {
            in 42f..75f -> 0.58f   // Yellows need extra darkening to read cleanly on Warm Paper
            in 76f..165f -> 0.54f  // Neon greens -> calm forest/sage
            in 166f..210f -> 0.58f // Bright cyans -> calm slate blue
            else -> 0.64f
        }
        if (value > maxVal) {
            value = maxVal
        } else if (value < 0.24f) {
            value = 0.30f
        }
    } else {
        // Matte Slate: lift dark saturated ink and soften neon brightness into chalky matte pastels
        if (sat > 0.46f) {
            sat = 0.28f + (sat - 0.46f) * 0.28f
        }
        value = when {
            value < 0.66f -> 0.76f
            value > 0.90f -> 0.85f
            else -> value
        }
    }

    hsv[1] = sat.coerceIn(0f, 1f)
    hsv[2] = value.coerceIn(0f, 1f)
    return Color(AndroidColor.HSVToColor(hsv)).copy(alpha = raw.alpha)
}
