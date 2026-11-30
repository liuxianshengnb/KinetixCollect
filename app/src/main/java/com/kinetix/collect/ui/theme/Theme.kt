package com.kinetix.collect.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val KinetixLightScheme = lightColorScheme(
    primary = InkPrimary,
    onPrimary = SurfaceWhite,
    secondary = SignalBlue,
    onSecondary = SurfaceWhite,
    tertiary = SignalOrange,
    onTertiary = SurfaceWhite,
    background = CanvasAlabaster,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    error = SignalRed,
    onError = SurfaceWhite
)

@Composable
fun KinetixCollectTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KinetixLightScheme,
        typography = KinetixTypography,
        content = content
    )
}
