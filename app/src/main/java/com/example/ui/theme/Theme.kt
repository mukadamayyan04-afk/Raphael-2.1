package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RaphaelDarkColorScheme = darkColorScheme(
    primary = PrimaryGold,
    onPrimary = OnPrimaryGold,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = AmberAccent,
    onSecondary = OnAmber,
    tertiary = EnergyOrange,
    onTertiary = OnAmber,
    background = BackgroundBlack,
    onBackground = TextPrimary,
    surface = SurfaceGraphite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BackgroundBlack,
    surfaceContainerLow = SurfaceSecondary,
    surfaceContainer = SurfaceGraphite,
    surfaceContainerHigh = SurfaceElevated,
    outline = BorderGraphite,
    outlineVariant = BorderGraphite,
    error = ErrorRed,
    onError = OnPrimaryGold,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
)

private val RaphaelShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun RaphaelTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RaphaelDarkColorScheme,
        typography = RaphaelTypography,
        shapes = RaphaelShapes,
        content = content,
    )
}
