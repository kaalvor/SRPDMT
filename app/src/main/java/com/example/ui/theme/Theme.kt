package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeStyle

private val EsportsObsidianScheme = darkColorScheme(
    primary = NeonRed,
    onPrimary = Color.White,
    primaryContainer = NeonRedDeep,
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = CyberCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = Color(0xFF0A2A33),
    onSecondaryContainer = Color(0xFFB3F6FF),
    tertiary = TacticalGreen,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceBright,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1D212C),
    error = NeonRedBright,
    onError = ObsidianVoid
)

private val AmoledStealthScheme = EsportsObsidianScheme.copy(
    background = AmoledBlack,
    surface = AmoledSurface,
    surfaceVariant = AmoledSurfaceHigh,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = AmoledBlack,
    surfaceContainer = AmoledSurface,
    surfaceContainerHigh = AmoledSurfaceHigh
)

val SrpdmtShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun SrpdmtTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.ESPORTS_OBSIDIAN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.ESPORTS_OBSIDIAN -> EsportsObsidianScheme
        AppThemeStyle.AMOLED_STEALTH -> AmoledStealthScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SrpdmtTypography,
        shapes = SrpdmtShapes,
        content = content
    )
}
