package sams.security.app.ui.screens.auditlog

import sams.security.app.ui.components.Reauth
import sams.security.app.ui.components.rememberChangeGate
import sams.security.app.ui.components.PrimaryButton
import sams.security.app.ui.components.SecondaryButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import sams.security.app.ui.components.SectionHeader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.app.ui.resolve
import sams.security.app.di.appContainer
import sams.security.app.ui.components.DetailCard
import sams.security.app.ui.components.EmptyState
import sams.security.app.ui.components.LabeledValue
import sams.security.app.ui.components.LoadingState
import sams.security.app.ui.components.PageControls
import sams.security.app.ui.components.Paging
import sams.security.core.ValueText
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.theme.LocalSpacing
import sams.security.store.Snapshot
import sams.security.store.SnapshotKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import sams.security.app.ui.components.ConfirmDialog
import sams.security.app.ui.components.ConfirmText
import sams.security.app.ui.ChangeMessages

/** Audit log: every recorded change, newest first, each undoable on its own while still applied (ADR 0007). */
@Composable
fun AuditLogRoute(nav: Navigator) {
    val container = appContainer()
    // Undo and restore make the phone less safe, so with the lock on they can ask again (ADR 0018).
    // The gate's ViewModel also keeps the message, the reload counter and the work across a rotation.
    val gate = rememberChangeGate()
    val scope = gate.scope
    var version by gate::version
    var page by rememberSaveable { mutableIntStateOf(0) }
    var message by gate::message
    // Read on IO: the history is a file read, and this page reloads it after every undo or restore.
    // produceState keeps the last lists while reloading, so the page doesn't flash empty.
    val loaded by produceState<Loaded?>(null, version) {
        value = withContext(Dispatchers.IO) { Loaded(container.changes.history(), container.changes.pending()) }
    }
    // Read here: saving a point runs from a click handler, outside composition. The label is stored with the point.
    val savedByYou = stringResource(R.string.audit_log_saved_by_you)
    fun finish(text: UiText) { message = text; version++; container.audit.refresh() }
    // The restore point being confirmed, by its time: a rotation keeps the dialog open.
    var confirmAt by rememberSaveable { mutableStateOf<Long?>(null) }
    val confirm = confirmAt?.let { at -> loaded?.history?.firstOrNull { it.kind == SnapshotKind.CHECKPOINT && it.atEpochMs == at } }
    confirm?.let { point ->
        ConfirmDialog(
            ConfirmText(
                stringResource(R.string.audit_log_restore_confirm_title),
                stringResource(R.string.audit_log_restore_confirm_body, point.label.orEmpty()),
                stringResource(R.string.audit_log_restore_confirm),
            ),
            onConfirm = {
                confirmAt = null
                gate.run(reauth = Reauth.CHANGES) { scope.launch {
                    finish(ChangeMessages.restored(withContext(Dispatchers.IO) { container.changes.restoreTo(point).values }))
                } }
            },
            onDismiss = { confirmAt = null },
        )
    }
    val raw = rawValueText()
    AppScaffold(title = stringResource(R.string.audit_log_title), nav = nav) { padding ->
        val (history, pending) = loaded ?: return@AppScaffold LoadingState(Modifier.padding(padding))
        AuditLogScreen(
            history, pending.size, message?.resolve(), padding,
            page = page,
            onPage = { page = it },
            onCreatePoint = {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { container.changes.createRestorePoint(savedByYou) }
                    finish(UiText.res(if (saved != null) R.string.audit_log_point_saved else R.string.audit_log_point_failed))
                }
            },
            onRestore = { confirmAt = it.atEpochMs },
            titleOf = { id ->
                // Per-app Shizuku changes are stored as `controlId@package`.
                val (base, app) = id.substringBefore('@') to id.substringAfter('@', "")
                val title = container.catalogue[base]?.title ?: base
                if (app.isEmpty()) title else "$title ($app)"
            },
            valueOf = { id, value ->
                val c = container.catalogue[id.substringBefore('@')]
                when {
                    value == null -> raw(null)
                    c != null && c.labels.containsKey(value) -> ValueText.label(c, value)
                    value.isEmpty() -> raw(value)
                    c != null -> ValueText.label(c, value)
                    else -> value
                }
            },
            onUndoAll = {
                gate.run(reauth = Reauth.CHANGES) { scope.launch {
                    finish(ChangeMessages.allUndone(withContext(Dispatchers.IO) { container.changes.revertAll().values }))
                } }
            },
            isUndoable = { s -> pending[s.controlId] == s },
            onUndo = { s ->
                gate.run(reauth = Reauth.CHANGES) { scope.launch {
                    finish(ChangeMessages.undone(withContext(Dispatchers.IO) { container.changes.revert(s.controlId) }))
                } }
            },
        )
    }
}

private data class Loaded(val history: List<Snapshot>, val pending: Map<String, Snapshot>)

@Composable
fun AuditLogScreen(
    history: List<Snapshot>,
    pendingCount: Int,
    message: String?,
    contentPadding: PaddingValues,
    titleOf: (String) -> String,
    onUndoAll: () -> Unit,
    valueOf: (controlId: String, value: String?) -> String = rawValueText().let { raw -> { _, v -> raw(v) } },
    isUndoable: (Snapshot) -> Boolean = { false },
    onUndo: (Snapshot) -> Unit = {},
    onCreatePoint: () -> Unit = {},
    onRestore: (Snapshot) -> Unit = {},
    /** Page of changes shown, newest first ([Paging]). */
    page: Int = 0,
    onPage: (Int) -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val points = history.filter { it.kind == SnapshotKind.CHECKPOINT }.asReversed()
    val changes = Paging.page(history.filter { it.kind != SnapshotKind.CHECKPOINT }.asReversed(), page)
    LazyColumn(Modifier.padding(contentPadding)) {
        item(key = "points-header") { SectionHeader(stringResource(R.string.audit_log_points_header)) }
        item(key = "points-intro") {
            Column(Modifier.padding(horizontal = spacing.gutter)) {
                Text(
                    stringResource(R.string.audit_log_points_intro),
                    style = MaterialTheme.typography.bodyMedium,
                )
                PrimaryButton(stringResource(R.string.audit_log_save_point), onCreatePoint, Modifier.padding(vertical = spacing.s))
            }
        }
        items(points, key = { "point-${it.atEpochMs}" }) { p ->
            DetailCard(p.label ?: stringResource(R.string.audit_log_restore_point)) {
                LabeledValue(stringResource(R.string.audit_log_saved), fmt.format(Date(p.atEpochMs)))
                SecondaryButton(stringResource(R.string.audit_log_restore_to_point), { onRestore(p) })
            }
        }
        item(key = "changes-header") { SectionHeader(stringResource(R.string.audit_log_changes_header)) }
        if (changes.items.isEmpty()) {
            item(key = "empty") {
                EmptyState(title = stringResource(R.string.audit_log_empty_title), body = stringResource(R.string.audit_log_empty_body))
            }
        } else {
            item(key = "undo-all") {
                Column(Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s)) {
                    Text(pluralStringResource(R.plurals.audit_log_undoable, pendingCount, pendingCount), style = MaterialTheme.typography.bodyLarge)
                    SecondaryButton(stringResource(R.string.audit_log_undo_all), onUndoAll, Modifier.padding(top = spacing.s), enabled = pendingCount > 0)
                }
                HorizontalDivider()
            }
        }
        message?.let { text ->
            item(key = "message") { Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s)) }
        }
        item(key = "pages-top") { PageControls(changes, onPage) }
        items(changes.items, key = { "${it.controlId}-${it.atEpochMs}-${it.kind}" }) { s ->
            val what = stringResource(
                when (s.kind) {
                    SnapshotKind.APPLY -> R.string.audit_log_kind_apply
                    SnapshotKind.REVERT -> R.string.audit_log_kind_revert
                    SnapshotKind.REJECTED -> R.string.audit_log_kind_rejected
                    SnapshotKind.RESTORE -> R.string.audit_log_kind_restore
                    SnapshotKind.CHECKPOINT -> R.string.audit_log_restore_point
                },
            )
            DetailCard(titleOf(s.controlId)) {
                LabeledValue(stringResource(R.string.audit_log_what_happened), what)
                LabeledValue(stringResource(R.string.audit_log_was), valueOf(s.controlId, s.before))
                LabeledValue(stringResource(R.string.audit_log_now), valueOf(s.controlId, s.after))
                LabeledValue(stringResource(R.string.audit_log_when), fmt.format(Date(s.atEpochMs)))
                if ((s.kind == SnapshotKind.APPLY || s.kind == SnapshotKind.RESTORE) && isUndoable(s)) {
                    SecondaryButton(stringResource(R.string.audit_log_undo_change), { onUndo(s) })
                }
            }
        }
        item(key = "pages-bottom") { PageControls(changes, onPage) }
    }
}

/** Shows a value the catalogue has no label for; unset and empty get words instead of nothing. */
@Composable
private fun rawValueText(): (String?) -> String {
    val notSet = stringResource(R.string.audit_log_value_not_set)
    val empty = stringResource(R.string.audit_log_value_empty)
    return { v -> when { v == null -> notSet; v.isEmpty() -> empty; else -> v } }
}
