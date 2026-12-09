package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalWavuAccent = staticCompositionLocalOf { WavuCoral }
val LocalWavuDarkTheme = staticCompositionLocalOf { false }

@Composable
fun WavuTheme(
    dynamicAccent: Color = WavuCoral,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val animatedAccent by animateColorAsState(
        targetValue = dynamicAccent,
        animationSpec = tween(durationMillis = 480),
        label = "wavu_accent",
    )

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = animatedAccent,
            onPrimary = Color.White,
            primaryContainer = animatedAccent.copy(alpha = 0.22f),
            onPrimaryContainer = WavuInkLight,
            secondary = WavuCobalt,
            onSecondary = Color.White,
            secondaryContainer = WavuCobalt.copy(alpha = 0.20f),
            onSecondaryContainer = WavuInkLight,
            tertiary = WavuAmber,
            background = WavuDarkBg,
            onBackground = WavuInkLight,
            surface = WavuDarkBgElevated,
            onSurface = WavuInkLight,
            surfaceVariant = WavuGlassSurface,
            onSurfaceVariant = WavuMutedLight,
            outline = WavuGlassBorder,
        )
    } else {
        lightColorScheme(
            primary = animatedAccent,
            onPrimary = Color.White,
            primaryContainer = animatedAccent.copy(alpha = 0.16f),
            onPrimaryContainer = WavuInk,
            secondary = WavuCobalt,
            onSecondary = Color.White,
            secondaryContainer = WavuCobalt.copy(alpha = 0.14f),
            onSecondaryContainer = WavuInk,
            tertiary = WavuAmber,
            background = WavuSkyBottom,
            onBackground = WavuInk,
            surface = WavuCardWhite,
            onSurface = WavuInk,
            surfaceVariant = WavuSkyMid,
            onSurfaceVariant = WavuMuted,
            outline = WavuCardBorder,
        )
    }

    CompositionLocalProvider(
        LocalWavuAccent provides animatedAccent,
        LocalWavuDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WavuTypography,
            content = content,
        )
    }
}
