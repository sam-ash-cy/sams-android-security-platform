package hardening.app.ui.components

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hardening.app.ui.theme.CodeStyle
import hardening.app.ui.theme.LocalSpacing
import kotlinx.coroutines.launch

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
            Text("Nothing scored yet", style = MaterialTheme.typography.headlineSmall)
        } else {
            Text("$hardened of $scored", style = MaterialTheme.typography.displaySmall)
            Text("settings hardened", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Button(onClick = onAction, modifier = Modifier.padding(top = spacing.m)) { Text(actionLabel) }
        }
    }
}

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
                TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) { Text(actionLabel) }
            }
        }
    }
}

/** A command the user runs on a computer, with a Copy button that confirms politely. */
@Composable
fun CommandBlock(command: String, modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s),
    ) {
        Column(Modifier.padding(start = spacing.m, end = spacing.s, top = spacing.m)) {
            SelectionContainer { Text(command, style = CodeStyle, modifier = Modifier.padding(end = spacing.s)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (copied) {
                    Text(
                        "Copied",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                TextButton(
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("command", command)))
                            copied = true
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = "Copy command" },
                ) { Text("Copy") }
            }
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().semantics { contentDescription = "Loading" }, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    CenteredMessage(title, body, modifier)
}

@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    CenteredMessage("Something went wrong", message, modifier) {
        if (onRetry != null) OutlinedButton(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun CenteredMessage(title: String, body: String, modifier: Modifier, action: @Composable () -> Unit = {}) {
    val spacing = LocalSpacing.current
    Column(
        modifier.fillMaxSize().padding(spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.s, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action()
    }
}
