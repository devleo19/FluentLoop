package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FluentLoopLightColorScheme = lightColorScheme(
    primary = LoopOrange,
    onPrimary = Color.White,
    primaryContainer = LoopOrangeContainer,
    onPrimaryContainer = LoopOnOrangeContainer,
    secondary = LoopYellow,
    onSecondary = LoopCharcoal,
    secondaryContainer = LoopYellowContainer,
    onSecondaryContainer = LoopOnYellowContainer,
    tertiary = LoopTeal,
    onTertiary = Color.White,
    tertiaryContainer = LoopTealContainer,
    onTertiaryContainer = LoopOnTealContainer,
    background = LoopCream,
    onBackground = LoopCharcoal,
    surface = LoopCream,
    onSurface = LoopCharcoal,
    surfaceVariant = LoopCreamVariant,
    onSurfaceVariant = LoopCharcoalMuted,
    surfaceContainerLowest = LoopCreamCard,
    surfaceContainerLow = Color(0xFFFFFBF4),
    surfaceContainer = LoopCreamHigh,
    surfaceContainerHigh = LoopCreamVariant,
    surfaceContainerHighest = LoopCreamHighest,
    outline = LoopOutline,
    outlineVariant = LoopCreamHighest,
    error = LoopCoral,
    onError = Color.White,
    errorContainer = LoopCoralContainer,
    onErrorContainer = LoopOnCoralContainer
)

private val FluentLoopDarkColorScheme = darkColorScheme(
    primary = LoopOrange,
    onPrimary = Color.White,
    primaryContainer = LoopDarkOrangeContainer,
    onPrimaryContainer = LoopOrangeContainer,
    secondary = LoopYellow,
    onSecondary = LoopCharcoal,
    secondaryContainer = LoopDarkYellowContainer,
    onSecondaryContainer = LoopYellowContainer,
    tertiary = LoopTeal,
    onTertiary = Color.White,
    tertiaryContainer = LoopDarkTealContainer,
    onTertiaryContainer = LoopTealContainer,
    background = LoopDarkBg,
    onBackground = LoopDarkOnSurface,
    surface = LoopDarkSurface,
    onSurface = LoopDarkOnSurface,
    surfaceVariant = LoopDarkCard,
    onSurfaceVariant = LoopDarkOnSurfaceMuted,
    surfaceContainerLowest = LoopDarkSurface,
    surfaceContainerLow = LoopDarkCard,
    surfaceContainer = LoopDarkCard,
    surfaceContainerHigh = LoopDarkCardHigh,
    surfaceContainerHighest = Color(0xFF423A34),
    outline = LoopDarkOutline,
    outlineVariant = LoopDarkCardHigh,
    error = LoopCoral,
    onError = Color.White,
    errorContainer = Color(0xFF5C1519),
    onErrorContainer = LoopCoralContainer
)

val FluentLoopShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FluentLoopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FluentLoopDarkColorScheme else FluentLoopLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FluentLoopTypography,
        shapes = FluentLoopShapes,
        content = content
    )
}
