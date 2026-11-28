package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CreamLightColorScheme = lightColorScheme(
    primary = Golden,
    onPrimary = PureWhite,
    primaryContainer = SoftBeige,
    onPrimaryContainer = DarkBrown,
    secondary = MediumBrown,
    onSecondary = PureWhite,
    secondaryContainer = WarmSand,
    onSecondaryContainer = DarkBrown,
    tertiary = DeepGold,
    onTertiary = PureWhite,
    background = CreamBg,
    onBackground = DarkBrown,
    surface = LightIvory,
    onSurface = DarkBrown,
    surfaceVariant = SoftBeige,
    onSurfaceVariant = MediumBrown,
    outline = Golden.copy(alpha = 0.55f),
    outlineVariant = SoftBeige,
    error = CrimsonError,
    onError = PureWhite
)

private val RoyalCreamColorScheme = lightColorScheme(
    primary = RoyalGold,
    onPrimary = PureWhite,
    primaryContainer = RoyalBeige,
    onPrimaryContainer = RoyalEspresso,
    secondary = MediumBrown,
    onSecondary = PureWhite,
    secondaryContainer = WarmSand,
    onSecondaryContainer = RoyalEspresso,
    tertiary = DeepGold,
    onTertiary = PureWhite,
    background = RoyalCreamBg,
    onBackground = RoyalEspresso,
    surface = RoyalIvory,
    onSurface = RoyalEspresso,
    surfaceVariant = RoyalBeige,
    onSurfaceVariant = MediumBrown,
    outline = RoyalGold.copy(alpha = 0.7f),
    outlineVariant = RoyalBeige,
    error = CrimsonError,
    onError = PureWhite
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FindDifferenceTheme(
    useRoyalTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (useRoyalTheme) RoyalCreamColorScheme else CreamLightColorScheme
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
