package dev.chantree.ui.theme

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
import dev.chantree.data.ThemeMode

val Orange = Color(0xFFFF4500)

@Immutable
data class ChanColors(
    val secondaryText: Color,
    val greentext: Color,
    val quote: Color,
    val highlight: Color,
    val divider: Color,
    val depth: List<Color>,
)

private val depthColors = listOf(
    Color(0xFF4FBCFF), Color(0xFFFF8717), Color(0xFF46D160),
    Color(0xFFFF66AC), Color(0xFFB98CFF), Color(0xFFFFD635),
)

private val darkChan = ChanColors(
    secondaryText = Color(0xFF818384),
    greentext = Color(0xFF8BC34A),
    quote = Color(0xFF4FBCFF),
    highlight = Color(0x33FF4500),
    divider = Color(0xFF343536),
    depth = depthColors,
)

private val lightChan = ChanColors(
    secondaryText = Color(0xFF787C7E),
    greentext = Color(0xFF5B8A00),
    quote = Color(0xFF0079D3),
    highlight = Color(0x22FF4500),
    divider = Color(0xFFEDEFF1),
    depth = depthColors.map { it.copy(alpha = 0.85f) },
)

val LocalChanColors = staticCompositionLocalOf { darkChan }

private val darkScheme = darkColorScheme(
    primary = Orange,
    onPrimary = Color.White,
    background = Color(0xFF0B0B0B),
    onBackground = Color(0xFFD7DADC),
    surface = Color(0xFF1A1A1B),
    onSurface = Color(0xFFD7DADC),
    surfaceVariant = Color(0xFF272729),
    onSurfaceVariant = Color(0xFFB0B3B5),
    surfaceContainer = Color(0xFF1A1A1B),
    surfaceContainerHigh = Color(0xFF272729),
    outline = Color(0xFF343536),
)

private val lightScheme = lightColorScheme(
    primary = Orange,
    onPrimary = Color.White,
    background = Color(0xFFDAE0E6),
    onBackground = Color(0xFF1C1C1C),
    surface = Color.White,
    onSurface = Color(0xFF1C1C1C),
    surfaceVariant = Color(0xFFF6F7F8),
    onSurfaceVariant = Color(0xFF4A4C4E),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF6F7F8),
    outline = Color(0xFFEDEFF1),
)

@Composable
fun LongChanTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalChanColors provides if (dark) darkChan else lightChan) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme else lightScheme,
            shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(16.dp)),
            content = content,
        )
    }
}

/** True when the effective theme is dark. */
@Composable
fun isDark(): Boolean = MaterialTheme.colorScheme.background == darkScheme.background
