package sams.security.app.ui.components

import androidx.compose.ui.res.stringResource
import sams.security.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import sams.security.app.ui.theme.LocalSpacing

/**
 * Dashboard score: "14 of 20 hardened" over a flat bar, plus at most one primary action.
 * The bar exposes its range to TalkBack.
 */
@Composable
fun ScoreHeader(
    hardened: Int,
    scored: Int,
    modifier: Modifier = Modifier,
    caption: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    Column(modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.m)) {
        if (scored == 0) {
            Text(stringResource(R.string.score_nothing_scored), style = MaterialTheme.typography.headlineSmall)
        } else {
            Text(stringResource(R.string.score_count, hardened, scored), style = MaterialTheme.typography.displaySmall)
            Text(stringResource(R.string.score_settings_hardened), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(
                progress = { hardened.toFloat() / scored },
                modifier = Modifier.fillMaxWidth().padding(top = spacing.m),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        if (caption != null) {
            Text(
                caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.s),
            )
        }
        if (actionLabel != null && onAction != null) {
            PrimaryButton(actionLabel, onAction, Modifier.padding(top = spacing.m))
        }
    }
}
