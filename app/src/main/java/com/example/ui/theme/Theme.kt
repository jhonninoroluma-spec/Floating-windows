package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class FloatHubSemanticColors(
    val ready: Color,
    val readyContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val monoAccent: Color,
)

private val DarkSemanticColors = FloatHubSemanticColors(
    ready = EmeraldReady,
    readyContainer = EmeraldContainerDark,
    warning = AmberWarn,
    warningContainer = AmberContainerDark,
    danger = CoralError,
    dangerContainer = CoralContainerDark,
    monoAccent = SoftCyan,
)

private val LightSemanticColors = FloatHubSemanticColors(
    ready = EmeraldLight,
    readyContainer = EmeraldContainerLight,
    warning = AmberLight,
    warningContainer = AmberContainerLight,
    danger = CoralLight,
    dangerContainer = CoralContainerLight,
    monoAccent = DeepCyan,
)

val LocalFloatHubColors = staticCompositionLocalOf { DarkSemanticColors }

private val FloatHubDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = MidnightCyan,
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = SoftCyan,
    secondary = IndigoGlow,
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = DeepIndigo,
    onSecondaryContainer = SoftIndigo,
    tertiary = EmeraldReady,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = Color(0xFFA7F3D0),
    error = CoralError,
    onError = Color(0xFF4C0519),
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFFCCD5),
    background = DarkBg,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

private val FloatHubLightColorScheme = lightColorScheme(
    primary = DeepCyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = MidnightCyan,
    secondary = IndigoCore,
    onSecondary = Color.White,
    secondaryContainer = SoftIndigo,
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = EmeraldLight,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = Color(0xFF064E3B),
    error = CoralLight,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF881337),
    background = LightBg,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

val FloatHubShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FloatHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FloatHubDarkColorScheme else FloatHubLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalFloatHubColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FloatHubTypography,
            shapes = FloatHubShapes,
            content = content,
        )
    }
}
