package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StudioExtendedColors(
    val background: Color = StudioBackground,
    val surface: Color = StudioSurface,
    val elevated: Color = StudioElevated,
    val glassSurface: Color = StudioGlassSurface,
    val border: Color = StudioBorder,
    val textPrimary: Color = StudioTextPrimary,
    val textSecondary: Color = StudioTextSecondary,
    val textMuted: Color = StudioTextMuted,
    val accentBlue: Color = StudioElectricBlue,
    val violetGlow: Color = StudioVioletGlow,
    val importCardTint: Color = StudioImportCardTint,
    val danger: Color = StudioDangerRed,
    val success: Color = StudioSuccessGreen,
    val warmTrack: Color = StudioWarmTrack,
    val coolTrack: Color = StudioCoolTrack
)

val LocalStudioColors = staticCompositionLocalOf { StudioExtendedColors() }

private val DarkStudioColorScheme = darkColorScheme(
    primary = StudioElectricBlue,
    onPrimary = Color.White,
    primaryContainer = StudioElectricBlueDark,
    onPrimaryContainer = StudioTextPrimary,
    secondary = StudioVioletGlow,
    onSecondary = Color.White,
    background = StudioBackground,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioElevated,
    onSurfaceVariant = StudioTextSecondary,
    outline = StudioBorder,
    outlineVariant = StudioBorder,
    error = StudioDangerRed,
    onError = Color.White
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CapaStudioTheme(
    content: @Composable () -> Unit
) {
    val extendedColors = StudioExtendedColors()
    CompositionLocalProvider(LocalStudioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = DarkStudioColorScheme,
            typography = StudioTypography,
            shapes = StudioShapes,
            content = content
        )
    }
}
