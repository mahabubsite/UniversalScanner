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

private val UniversalLightColorScheme = lightColorScheme(
    primary = OpticalCyanPrimary,
    onPrimary = Color.White,
    primaryContainer = OpticalCyanContainer,
    onPrimaryContainer = OnOpticalCyanContainer,
    secondary = OpticalTealSecondary,
    onSecondary = Color.White,
    secondaryContainer = OpticalTealContainer,
    onSecondaryContainer = OnOpticalTealContainer,
    tertiary = OpticalIndigoTertiary,
    onTertiary = Color.White,
    tertiaryContainer = OpticalIndigoContainer,
    onTertiaryContainer = OnOpticalIndigoContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = AlertRose,
    onError = Color.White
)

private val UniversalDarkColorScheme = darkColorScheme(
    primary = DarkCyanPrimary,
    onPrimary = DarkOnCyanPrimary,
    primaryContainer = DarkCyanContainer,
    onPrimaryContainer = DarkOnCyanContainer,
    secondary = DarkTealSecondary,
    onSecondary = DarkOnTealSecondary,
    secondaryContainer = DarkTealContainer,
    onSecondaryContainer = DarkOnTealContainer,
    tertiary = DarkIndigoTertiary,
    onTertiary = DarkOnIndigoTertiary,
    tertiaryContainer = DarkIndigoContainer,
    onTertiaryContainer = DarkOnIndigoContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

// Restrained precision corners (avoiding excessive bubbly rounding)
private val UniversalShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun UniversalScannerTheme(
    themeMode: String = "light",
    isBengali: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "system" -> isSystemInDarkTheme()
        else -> false // Light theme default per design spec
    }

    val colorScheme = if (darkTheme) UniversalDarkColorScheme else UniversalLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = universalTypography(isBengali = isBengali),
        shapes = UniversalShapes,
        content = content
    )
}
