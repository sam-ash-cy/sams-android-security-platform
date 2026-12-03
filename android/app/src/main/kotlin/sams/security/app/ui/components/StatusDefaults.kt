package sams.security.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sams.security.app.R
import sams.security.app.ui.theme.LocalSpacing
import sams.security.core.Status

/**
 * The only place a [Status] becomes something visible (ADR 0009). Every status has its own
 * glyph shape and word, so meaning never depends on colour.
 */
object StatusDefaults {
    val GlyphSize: Dp = 20.dp

    /** A resource id, so the audit report can resolve it outside composition too. */
    @StringRes
    fun label(status: Status): Int = when (status) {
        Status.PASS -> R.string.status_pass
        Status.FAIL -> R.string.status_fail
        Status.MANUAL -> R.string.status_manual
        Status.UNKNOWN -> R.string.status_unknown
        Status.INFO -> R.string.status_info
    }

    /** Statuses that ask the user to do something, in the order a list should show them. */
    val attentionOrder: List<Status> = listOf(Status.FAIL, Status.MANUAL, Status.UNKNOWN, Status.INFO, Status.PASS)

    fun needsAttention(status: Status): Boolean = status == Status.FAIL || status == Status.MANUAL
}

/** Decorative: the label next to it carries the meaning for TalkBack. */
@Composable
fun StatusGlyph(status: Status, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.onSurface
    val sized = modifier.size(StatusDefaults.GlyphSize)
    when (status) {
        Status.PASS -> Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = sized, tint = tint)
        Status.FAIL -> Icon(Icons.Outlined.Warning, contentDescription = null, modifier = sized, tint = tint)
        Status.MANUAL -> Icon(Icons.Outlined.Settings, contentDescription = null, modifier = sized, tint = tint)
        Status.INFO -> Icon(Icons.Outlined.Info, contentDescription = null, modifier = sized, tint = tint)
        Status.UNKNOWN -> Canvas(sized) {
            val y = size.height / 2
            drawLine(tint, Offset(size.width * 0.2f, y), Offset(size.width * 0.8f, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

/** Glyph plus word, e.g. "✓ Hardened". */
@Composable
fun StatusLabel(status: Status, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusGlyph(status)
        Text(stringResource(StatusDefaults.label(status)), style = MaterialTheme.typography.bodyMedium)
    }
}
