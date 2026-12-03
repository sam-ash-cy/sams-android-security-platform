package sams.security.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import sams.security.app.ui.theme.LocalSpacing

/** Outlined notice with an optional action, e.g. the current access level. */
@Composable
fun InfoBanner(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s),
    ) {
        Column(Modifier.padding(start = spacing.m, end = spacing.s, top = spacing.m, bottom = if (actionLabel != null) spacing.xs else spacing.m)) {
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = spacing.s))
            if (actionLabel != null && onAction != null) {
                LinkButton(actionLabel, onAction, Modifier.align(Alignment.End))
            }
        }
    }
}
