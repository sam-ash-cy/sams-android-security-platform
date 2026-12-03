package sams.security.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 8 dp rhythm. [gutter] is the screen edge inset; [section] is the gap above a section header. */
@Immutable
data class Spacing(
    val xs: Dp = 4.dp,
    val s: Dp = 8.dp,
    val m: Dp = 16.dp,
    val l: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val gutter: Dp = 16.dp,
    val section: Dp = 24.dp,
    val minRow: Dp = 56.dp,
)

val LocalSpacing = staticCompositionLocalOf { Spacing() }
