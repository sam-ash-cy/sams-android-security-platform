package sams.security.app.ui.components

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import sams.security.app.ui.theme.LocalSpacing

/** Shown on every page while the App log has problems the user hasn't seen yet. */
@Composable
fun ProblemBanner(count: Int, onOpen: () -> Unit) {
    val spacing = LocalSpacing.current
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = spacing.gutter, end = spacing.s, top = spacing.xs, bottom = spacing.xs),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Text(
                pluralStringResource(R.plurals.problem_banner_count, count, count),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(start = spacing.s),
            )
            LinkButton(stringResource(R.string.problem_banner_view), onOpen)
        }
    }
}
