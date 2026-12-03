package hardening.app.ui.screens.history

import hardening.app.ui.components.Reauth
import hardening.app.ui.components.rememberChangeGate
import hardening.app.ui.components.LinkButton
import hardening.app.ui.components.PrimaryButton
import hardening.app.ui.components.SecondaryButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import hardening.app.ui.components.SectionHeader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hardening.app.di.appContainer
import hardening.app.ui.components.DetailCard
import hardening.app.ui.components.EmptyState
import hardening.app.ui.components.LabeledValue
import hardening.core.ValueText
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

/** Audit log: every recorded change, newest first, each undoable on its own while still applied (ADR 0007). */
@Composable
fun HistoryScreen(nav: Navigator) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val history = remember(version) { container.changes.history() }
    val pending = remember(version) { container.changes.pending() }
    fun finish(text: String) { message = text; version++; container.audit.refresh() }
    var confirm by remember { mutableStateOf<Snapshot?>(null) }
    // Undo and restore make the phone less safe, so with the lock on they can ask again (ADR 0018).
    val gate = rememberChangeGate()
    confirm?.let { point ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Restore to this point?") },
            text = { Text("Every setting this app changed after \"${point.label.orEmpty()}\" is put back to how it was then. You can undo this afterwards.") },
            confirmButton = {
                LinkButton("Restore", onClick = {
                    confirm = null
                    gate.run(reauth = Reauth.CHANGES) { scope.launch {
                        val results = withContext(Dispatchers.IO) { container.changes.restoreTo(point).values }
                        val failed = results.count { it !is ChangeResult.Verified }
                        finish(
                            when {
                                results.isEmpty() -> "Nothing changed since that restore point"
                                failed == 0 -> if (results.size == 1) "Restored 1 setting" else "Restored ${results.size} settings"
                                else -> "Restored ${results.size - failed} of ${results.size}. See the App log for the rest"
                            },
                        )
                    } }
                })
            },
            dismissButton = { LinkButton("Cancel", { confirm = null }) },
        )
    }
    AppScaffold(title = "Audit log", nav = nav) { padding ->
        HistoryContent(
            history, pending.size, message, padding,
            onCreatePoint = {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { container.changes.createRestorePoint("Saved by you") }
                    finish(if (saved != null) "Restore point saved" else "Couldn't save the restore point. See the App log")
                }
            },
            onRestore = { confirm = it },
            titleOf = { id ->
                // Per-app Shizuku changes are stored as `controlId@package`.
                val (base, app) = id.substringBefore('@') to id.substringAfter('@', "")
                val title = container.catalogue[base]?.title ?: base
                if (app.isEmpty()) title else "$title ($app)"
            },
            valueOf = { id, value ->
                val c = container.catalogue[id.substringBefore('@')]
                when {
                    value == null -> "Not set (Android default)"
                    c != null && c.labels.containsKey(value) -> ValueText.label(c, value)
                    value.isEmpty() -> "Empty"
                    c != null -> ValueText.label(c, value)
                    else -> value
                }
            },
            onUndoAll = {
                gate.run(reauth = Reauth.CHANGES) { scope.launch {
                    val results = withContext(Dispatchers.IO) { container.changes.revertAll().values }
                    val failed = results.count { it !is ChangeResult.Verified }
                    finish("Undid ${results.size - failed} of ${results.size}" + if (failed > 0) " ($failed could not be undone)" else "")
                } }
            },
            isUndoable = { s -> pending[s.controlId] == s },
            onUndo = { s ->
                gate.run(reauth = Reauth.CHANGES) { scope.launch {
                    val r = withContext(Dispatchers.IO) { container.changes.revert(s.controlId) }
                    finish(if (r is ChangeResult.Verified) "Undone, put back as it was" else "Couldn't undo it: ${(r as? ChangeResult.Failed)?.reason ?: "Android kept another value"}")
                } }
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
    valueOf: (controlId: String, value: String?) -> String = { _, v -> v.shown() },
    isUndoable: (Snapshot) -> Boolean = { false },
    onUndo: (Snapshot) -> Unit = {},
    onCreatePoint: () -> Unit = {},
    onRestore: (Snapshot) -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val points = history.filter { it.kind == SnapshotKind.CHECKPOINT }.asReversed()
    val changes = history.filter { it.kind != SnapshotKind.CHECKPOINT }.asReversed()
    LazyColumn(Modifier.padding(contentPadding)) {
        item(key = "points-header") { SectionHeader("Restore points") }
        item(key = "points-intro") {
            Column(Modifier.padding(horizontal = spacing.gutter)) {
                Text(
                    "A restore point remembers how things are now. Restoring puts back every setting this app changed after it. " +
                        "One is saved automatically before each bundle.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                PrimaryButton("Save a restore point now", onCreatePoint, Modifier.padding(vertical = spacing.s))
            }
        }
        items(points, key = { "point-${it.atEpochMs}" }) { p ->
            DetailCard(p.label ?: "Restore point") {
                LabeledValue("Saved", fmt.format(Date(p.atEpochMs)))
                SecondaryButton("Restore to this point", { onRestore(p) })
            }
        }
        item(key = "changes-header") { SectionHeader("Changes") }
        if (changes.isEmpty()) {
            item(key = "empty") {
                EmptyState(title = "No changes yet", body = "Every setting this app changes will be listed here with the time and an undo.")
            }
        } else {
            item(key = "undo-all") {
                Column(Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s)) {
                    Text(if (pendingCount == 1) "1 change can be undone" else "$pendingCount changes can be undone", style = MaterialTheme.typography.bodyLarge)
                    SecondaryButton("Undo all", onUndoAll, Modifier.padding(top = spacing.s), enabled = pendingCount > 0)
                }
                HorizontalDivider()
            }
        }
        message?.let { text ->
            item(key = "message") { Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s)) }
        }
        items(changes, key = { "${it.controlId}-${it.atEpochMs}-${it.kind}" }) { s ->
            val what = when (s.kind) {
                SnapshotKind.APPLY -> "Hardened by this app"
                SnapshotKind.REVERT -> "Undone, put back as it was"
                SnapshotKind.REJECTED -> "Android refused the change, nothing was changed"
                SnapshotKind.RESTORE -> "Put back to a restore point"
                SnapshotKind.CHECKPOINT -> "Restore point"
            }
            DetailCard(titleOf(s.controlId)) {
                LabeledValue("What happened", what)
                LabeledValue("Was", valueOf(s.controlId, s.before))
                LabeledValue("Now", valueOf(s.controlId, s.after))
                LabeledValue("When", fmt.format(Date(s.atEpochMs)))
                if ((s.kind == SnapshotKind.APPLY || s.kind == SnapshotKind.RESTORE) && isUndoable(s)) {
                    SecondaryButton("Undo this change", { onUndo(s) })
                }
            }
        }
    }
}

private fun String?.shown(): String = when { this == null -> "Not set (Android default)"; isEmpty() -> "Empty"; else -> this }
