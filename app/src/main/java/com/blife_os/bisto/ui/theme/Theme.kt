package com.blife_os.bisto.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The whole look of Blife lives in this file: near-black surfaces, one accent, no gradients.
 * Change these values to re-skin every screen.
 */
object BlifePalette {
    val Background = Color(0xFF0A0B0D)
    val Surface = Color(0xFF12141A)
    val SurfaceRaised = Color(0xFF191C23)
    val Outline = Color(0xFF262A33)
    val TextPrimary = Color(0xFFECEDEF)
    val TextSecondary = Color(0xFF9AA1AC)
    val Accent = Color(0xFF7AA2FF)
    val AccentMuted = Color(0xFF24304F)
    val Danger = Color(0xFFFF6B6B)
    val Success = Color(0xFF57C88A)
    val Warning = Color(0xFFE7B24B)
}

private val BlifeColorScheme = darkColorScheme(
    primary = BlifePalette.Accent,
    onPrimary = BlifePalette.Background,
    primaryContainer = BlifePalette.AccentMuted,
    onPrimaryContainer = BlifePalette.TextPrimary,
    secondary = BlifePalette.TextSecondary,
    onSecondary = BlifePalette.Background,
    background = BlifePalette.Background,
    onBackground = BlifePalette.TextPrimary,
    surface = BlifePalette.Surface,
    onSurface = BlifePalette.TextPrimary,
    surfaceVariant = BlifePalette.SurfaceRaised,
    onSurfaceVariant = BlifePalette.TextSecondary,
    surfaceContainer = BlifePalette.Surface,
    surfaceContainerHigh = BlifePalette.SurfaceRaised,
    outline = BlifePalette.Outline,
    outlineVariant = BlifePalette.Outline,
    error = BlifePalette.Danger,
    onError = BlifePalette.Background,
    scrim = Color(0xCC000000)
)

private val BlifeTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
)

private val BlifeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun BlifeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BlifeColorScheme,
        typography = BlifeTypography,
        shapes = BlifeShapes,
        content = content
    )
}
