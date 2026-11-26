package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldLight,
    onPrimary = Color(0xFF003828),
    primaryContainer = EmeraldDark,
    onPrimaryContainer = MintSoft,

    secondary = TealLight,
    onSecondary = Color(0xFF003734),
    secondaryContainer = TealDark,
    onSecondaryContainer = TealSoftContainer,

    tertiary = AmberLight,
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = AmberTertiary,
    onTertiaryContainer = AmberSoft,

    error = ExpenseRedLight,
    onError = Color(0xFF4C0010),
    errorContainer = Color(0xFF881337),
    onErrorContainer = ExpenseRedContainer,

    background = BackgroundDark,
    onBackground = TextPrimaryDark,

    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceContainerDark,
    onSurfaceVariant = TextSecondaryDark,

    surfaceContainer = SurfaceContainerDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainerHigh = SurfaceContainerHighDark,

    outline = OutlineDark,
    outlineVariant = OutlineVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = MintSoft,
    onPrimaryContainer = EmeraldDark,

    secondary = TealPrimary,
    onSecondary = Color.White,
    secondaryContainer = TealSoftContainer,
    onSecondaryContainer = TealDark,

    tertiary = AmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AmberSoft,
    onTertiaryContainer = Color(0xFF452B00),

    error = ExpenseRed,
    onError = Color.White,
    errorContainer = ExpenseRedContainer,
    onErrorContainer = Color(0xFF4C0010),

    background = BackgroundLight,
    onBackground = TextPrimaryLight,

    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceContainerLowLight,
    onSurfaceVariant = TextSecondaryLight,

    surfaceContainer = SurfaceContainerLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainerHigh = SurfaceContainerHighLight,

    outline = OutlineLight,
    outlineVariant = OutlineVariantLight
)

@Composable
expect fun platformDynamicColorScheme(darkTheme: Boolean, dynamicColor: Boolean): ColorScheme?

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = platformDynamicColorScheme(darkTheme, dynamicColor) ?: when {
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
