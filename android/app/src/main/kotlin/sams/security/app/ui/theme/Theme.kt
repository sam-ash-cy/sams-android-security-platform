package sams.security.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import sams.security.core.Accent

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
)

/**
 * Black on white or white on black, following the system setting (ADR 0009).
 * A brand accent, if set, replaces only `primary` (switches, selected state), never surfaces or text (ADR 0008).
 */
@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), accent: Accent? = null, content: @Composable () -> Unit) {
    val base = if (darkTheme) DarkColors else LightColors
    val tint = accent?.let { parseHex(if (darkTheme) it.dark else it.light) }
    CompositionLocalProvider(LocalSpacing provides Spacing()) {
        MaterialTheme(
            colorScheme = if (tint == null) base else base.copy(primary = tint),
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/** "#RRGGBB" to an opaque colour; anything else is ignored so a bad brand file can't crash the app. */
internal fun parseHex(hex: String): Color? =
    if (Regex("^#[0-9A-Fa-f]{6}$").matches(hex)) Color(0xFF000000 or hex.substring(1).toLong(16)) else null
