package sams.security.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

private val Base = Typography()

/** System font throughout. Medium weight marks titles; figures are tabular so counts line up. */
internal val AppTypography = Base.copy(
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.Medium),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Medium),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.Medium),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.Medium),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.Medium),
)

/** Monospace style for copyable commands and raw values. */
internal val CodeStyle: TextStyle
    get() = Base.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
