package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MayaDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = ObsidianVoid,
    primaryContainer = DeepIndigo,
    onPrimaryContainer = LavenderWhite,
    secondary = SapphireBlue,
    onSecondary = ObsidianVoid,
    secondaryContainer = ColorTokens.SapphireContainer,
    onSecondaryContainer = LavenderWhite,
    tertiary = OrchidGlow,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = LavenderWhite,
    surface = ObsidianSurface,
    onSurface = LavenderWhite,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SlateMist,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardElevated,
    surfaceContainerHighest = ColorTokens.ObsidianHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = CoralError,
    onError = ObsidianVoid,
    errorContainer = DeepErrorContainer,
    onErrorContainer = LavenderWhite
)

private object ColorTokens {
    val SapphireContainer = androidx.compose.ui.graphics.Color(0xFF103253)
    val ObsidianHighest = androidx.compose.ui.graphics.Color(0xFF212654)
}

val MayaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MayaAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MayaDarkColorScheme,
        typography = MayaTypography,
        shapes = MayaShapes,
        content = content
    )
}
