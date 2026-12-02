package hardening.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Monochrome only (ADR 0009): black, white and greys. No gradients.
private val Light = lightColorScheme(
    primary = Color.Black, onPrimary = Color.White, background = Color.White, onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black, surfaceVariant = Color(0xFFF0F0F0),
    onSurfaceVariant = Color(0xFF555555), outline = Color(0xFF999999),
    secondary = Color.Black, onSecondary = Color.White,
)
private val Dark = darkColorScheme(
    primary = Color.White, onPrimary = Color.Black, background = Color.Black, onBackground = Color.White,
    surface = Color.Black, onSurface = Color.White, surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFAAAAAA), outline = Color(0xFF666666),
    secondary = Color.White, onSecondary = Color.Black,
)

@Composable
fun MonoTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
