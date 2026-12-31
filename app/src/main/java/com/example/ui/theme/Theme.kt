package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

val LocalVotoPalette = staticCompositionLocalOf { LightPalette }

val VotoShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object VotoTheme {
    val colors: VotoPalette
        @Composable get() = LocalVotoPalette.current
}

@Composable
fun VotoControlTheme(
    darkTheme: Boolean,
    highContrast: Boolean = false,
    textScaleLevel: Int = 0, // 0=1.0x, 1=1.15x, 2=1.3x
    content: @Composable () -> Unit
) {
    val palette = when {
        darkTheme && highContrast -> DarkHighContrastPalette
        darkTheme -> DarkPalette
        highContrast -> LightHighContrastPalette
        else -> LightPalette
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.pri,
            onPrimary = palette.onPri,
            primaryContainer = palette.chip,
            onPrimaryContainer = palette.acc,
            secondary = palette.urna,
            onSecondary = palette.onPri,
            background = palette.papel,
            onBackground = palette.txt,
            surface = palette.card,
            onSurface = palette.txt,
            surfaceVariant = palette.chip,
            onSurfaceVariant = palette.suave,
            outline = palette.linea,
            error = palette.sello,
            errorContainer = palette.erBg,
            onErrorContainer = palette.erTx
        )
    } else {
        lightColorScheme(
            primary = palette.pri,
            onPrimary = palette.onPri,
            primaryContainer = palette.chip,
            onPrimaryContainer = palette.acc,
            secondary = palette.urna,
            onSecondary = palette.onPri,
            background = palette.papel,
            onBackground = palette.txt,
            surface = palette.card,
            onSurface = palette.txt,
            surfaceVariant = palette.chip,
            onSurfaceVariant = palette.suave,
            outline = palette.linea,
            error = palette.sello,
            errorContainer = palette.erBg,
            onErrorContainer = palette.erTx
        )
    }

    val baseDensity = LocalDensity.current
    val factor = when (textScaleLevel) {
        1 -> 1.13f
        2 -> 1.26f
        else -> 1.0f
    }
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * factor
    )

    CompositionLocalProvider(
        LocalVotoPalette provides palette,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VotoTypography,
            shapes = VotoShapes,
            content = content
        )
    }
}
