package sams.security.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import sams.security.app.ui.theme.LocalSpacing

/** A paragraph of body text on the page gutter, between rows and sections. */
@Composable
fun Paragraph(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium) {
    val spacing = LocalSpacing.current
    Text(text, style = style, modifier = modifier.padding(horizontal = spacing.gutter, vertical = spacing.s))
}
