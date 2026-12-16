package com.kir3e.pdfreader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkTrackInactive,
    error = DarkError
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightTrackInactive,
    error = LightError
)

private val PdfReaderShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Immutable
data class ReaderExtendedColors(
    val readerPanel: Color,
    val pillActive: Color,
    val trackInactive: Color
)

val LocalReaderExtendedColors = staticCompositionLocalOf {
    ReaderExtendedColors(
        readerPanel = DarkReaderPanel,
        pillActive = DarkPillActive,
        trackInactive = DarkTrackInactive
    )
}

@Composable
fun PdfReaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        ReaderExtendedColors(
            readerPanel = DarkReaderPanel,
            pillActive = DarkPillActive,
            trackInactive = DarkTrackInactive
        )
    } else {
        ReaderExtendedColors(
            readerPanel = LightSurface,
            pillActive = LightSurfaceVariant,
            trackInactive = LightTrackInactive
        )
    }

    CompositionLocalProvider(LocalReaderExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PdfReaderTypography,
            shapes = PdfReaderShapes,
            content = content
        )
    }
}
