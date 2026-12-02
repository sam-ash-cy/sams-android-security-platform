package hardening.app.ui.screens.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hardening.app.di.appContainer
import hardening.app.ui.components.EmptyState
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.theme.LocalSpacing
import hardening.store.ChangeResult
import hardening.store.Snapshot
import hardening.store.SnapshotKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** Every recorded change, newest first, with Undo all for what is still applied (ADR 0007). */
@Composable
fun HistoryScreen(nav: Navigator) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val history = remember(version) { container.changes.history() }
    val pending = remember(version) { container.changes.pending().size }
    AppScaffold(title = "History", nav = nav) { padding ->
        HistoryContent(
            history, pending, message, padding,
            titleOf = { id ->
                // Per-app Shizuku changes are stored as `controlId@package`.
                val (base, app) = id.substringBefore('@') to id.substringAfter('@', "")
                val title = container.catalogue[base]?.title ?: base
                if (app.isEmpty()) title else "$title ($app)"
            },
            onUndoAll = {
                scope.launch {
                    val results = withContext(Dispatchers.IO) { container.changes.revertAll().values }
                    val failed = results.count { it !is ChangeResult.Verified }
                    message = "Undid ${results.size - failed} of ${results.size}" + if (failed > 0) "; $failed could not be undone" else ""
                    version++
                    container.audit.refresh()
                }
            },
        )
    }
}

@Composable
fun HistoryContent(
    history: List<Snapshot>,
    pendingCount: Int,
    message: String?,
    contentPadding: PaddingValues,
    titleOf: (String) -> String,
    onUndoAll: () -> Unit,
) {
    val spacing = LocalSpacing.current
    if (history.isEmpty()) {
        EmptyState(
            title = "No changes yet",
            body = "Every setting this app changes will be listed here with the time and an undo.",
            modifier = Modifier.padding(contentPadding),
        )
        return
    }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    LazyColumn(Modifier.padding(contentPadding)) {
        item {
            Column(Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s)) {
                Text("$pendingCount change(s) can be undone", style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = onUndoAll, enabled = pendingCount > 0, modifier = Modifier.padding(top = spacing.s)) {
                    Text("Undo all")
                }
                message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = spacing.s)) }
            }
            HorizontalDivider()
        }
        items(history.asReversed()) { s ->
            Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.m)) {
                val verb = when (s.kind) {
                    SnapshotKind.APPLY -> "Applied"; SnapshotKind.REVERT -> "Undone"; SnapshotKind.REJECTED -> "Rejected by the system"
                }
                Text("$verb · ${titleOf(s.controlId)}", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${s.before.shown()} → ${s.after.shown()} · ${fmt.format(Date(s.atEpochMs))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
        }
    }
}

private fun String?.shown(): String = when { this == null -> "unset"; isEmpty() -> "(empty)"; else -> this }
