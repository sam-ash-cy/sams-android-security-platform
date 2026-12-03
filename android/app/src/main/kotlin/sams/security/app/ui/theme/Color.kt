package sams.security.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Monochrome only (ADR 0009). Text contrast on its surface: ink 18:1, muted 7:1, outline 4.5:1.
private val Ink = Color(0xFF111111)
private val Paper = Color(0xFFFFFFFF)
private val Night = Color(0xFF000000)
private val Chalk = Color(0xFFEDEDED)

internal val LightColors = lightColorScheme(
    primary = Ink, onPrimary = Paper,
    secondary = Ink, onSecondary = Paper,
    tertiary = Ink, onTertiary = Paper,
    background = Paper, onBackground = Ink,
    surface = Paper, onSurface = Ink,
    surfaceVariant = Color(0xFFF2F2F2), onSurfaceVariant = Color(0xFF555555),
    surfaceContainerLowest = Paper, surfaceContainerLow = Color(0xFFF7F7F7),
    surfaceContainer = Color(0xFFF2F2F2), surfaceContainerHigh = Color(0xFFECECEC),
    surfaceContainerHighest = Color(0xFFE6E6E6),
    outline = Color(0xFF767676), outlineVariant = Color(0xFFE0E0E0),
    error = Ink, onError = Paper,
)

internal val DarkColors = darkColorScheme(
    primary = Chalk, onPrimary = Night,
    secondary = Chalk, onSecondary = Night,
    tertiary = Chalk, onTertiary = Night,
    background = Night, onBackground = Chalk,
    surface = Night, onSurface = Chalk,
    surfaceVariant = Color(0xFF1A1A1A), onSurfaceVariant = Color(0xFFA8A8A8),
    surfaceContainerLowest = Night, surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF161616), surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF1E1E1E),
    outline = Color(0xFF8A8A8A), outlineVariant = Color(0xFF2A2A2A),
    error = Chalk, onError = Night,
)
