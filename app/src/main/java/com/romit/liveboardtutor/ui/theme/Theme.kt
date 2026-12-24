package com.romit.liveboardtutor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val WarmPaperColors = lightColorScheme(
    primary = WarmPaperPalette.accentBlue,
    onPrimary = Color(0xFFFFFEFA),
    primaryContainer = Color(0xFFDDE6EE),
    onPrimaryContainer = Color(0xFF1D3956),
    secondary = WarmPaperPalette.successGreen,
    onSecondary = Color(0xFFFFFEFA),
    secondaryContainer = Color(0xFFDFEBE2),
    onSecondaryContainer = Color(0xFF21422E),
    tertiary = WarmPaperPalette.warningTerracotta,
    onTertiary = Color(0xFFFFFEFA),
    background = WarmPaperPalette.canvasBackground,
    onBackground = WarmPaperPalette.inkMain,
    surface = WarmPaperPalette.surfaceElevated,
    onSurface = WarmPaperPalette.inkMain,
    surfaceVariant = Color(0xFFF0ECE2),
    onSurfaceVariant = WarmPaperPalette.inkSecondary,
    outline = Color(0xFFCFC8B8),
    outlineVariant = WarmPaperPalette.divider,
    error = WarmPaperPalette.warningTerracotta,
    onError = Color(0xFFFFFEFA),
)

private val MatteSlateColors = darkColorScheme(
    primary = MatteSlatePalette.accentBlue,
    onPrimary = Color(0xFF1E262A),
    primaryContainer = Color(0xFF354550),
    onPrimaryContainer = Color(0xFFE8E5DC),
    secondary = MatteSlatePalette.successGreen,
    onSecondary = Color(0xFF1F2B23),
    secondaryContainer = Color(0xFF334238),
    onSecondaryContainer = Color(0xFFE8E5DC),
    tertiary = MatteSlatePalette.warningTerracotta,
    onTertiary = Color(0xFF242B2E),
    background = MatteSlatePalette.canvasBackground,
    onBackground = MatteSlatePalette.inkMain,
    surface = MatteSlatePalette.surfaceElevated,
    onSurface = MatteSlatePalette.inkMain,
    surfaceVariant = Color(0xFF374247),
    onSurfaceVariant = MatteSlatePalette.inkSecondary,
    outline = Color(0xFF525F66),
    outlineVariant = MatteSlatePalette.divider,
    error = MatteSlatePalette.warningTerracotta,
    onError = Color(0xFF242B2E),
)

private val AppTypography = Typography(
    titleMedium = TextStyle(
        fontFamily = UiFontFamily,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = UiFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold,
    ),
    bodyMedium = TextStyle(
        fontFamily = UiFontFamily,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontFamily = UiFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontFamily = UiFontFamily,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelSmall = TextStyle(
        fontFamily = UiFontFamily,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.15.sp,
    ),
)

@Composable
fun LiveBoardTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) MatteSlatePalette else WarmPaperPalette
    val colorScheme = if (darkTheme) MatteSlateColors else WarmPaperColors
    CompositionLocalProvider(LocalBoardPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
