package hardening.app.ui.screens.bundle

import hardening.app.ui.components.ChangeGateDialog
import hardening.app.ui.components.ConfirmText
import hardening.app.ui.components.Reauth
import hardening.app.ui.components.rememberChangeGate
import hardening.app.ui.components.PrimaryButton
import hardening.app.ui.components.SecondaryButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import hardening.app.data.AuditLoad
import hardening.app.data.AuditRepository
import hardening.app.data.AuditSnapshot
import hardening.app.di.appContainer
import hardening.app.ui.components.EmptyState
import hardening.app.ui.components.ErrorState
import hardening.app.ui.components.InfoBanner
import hardening.app.ui.components.LoadingState
import hardening.app.ui.components.RowDivider
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.components.StatusRow
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.navigation.Route
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.core.Bundle
import hardening.core.Control
import hardening.core.Evaluator
import hardening.core.Mechanism
import hardening.core.Status
import hardening.core.Tier
import hardening.store.BundlePlanner
import hardening.store.BundleRunner
import hardening.core.AppSettings
import hardening.store.BundleStep
import hardening.store.ChangeResult
import hardening.store.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One control in the preview. [listId] is set for a domain list, which opens its export page. */
@Immutable
data class BundleRowUi(val id: String, val title: String, val status: Status, val note: String?, val listId: String? = null)

@Immutable
data class BundlePreviewUi(
    val title: String,
    val summary: String,
    val toApply: List<BundleRowUi>,
    val done: List<BundleRowUi>,
    val skipped: List<BundleRowUi>,
    /** Changes to this bundle's controls that Undo can restore. */
    val undoable: Int,
    val needsAccess: Boolean,
    /** Some controls would be applied once Shizuku is running. */
    val needsShizuku: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
)

sealed interface BundlePreviewUiState {
    data object Loading : BundlePreviewUiState
    data class Error(val message: String) : BundlePreviewUiState
    data object Missing : BundlePreviewUiState
    data class Content(val bundle: BundlePreviewUi) : BundlePreviewUiState
}

private data class Activity(val busy: Boolean = false, val message: String? = null, val version: Int = 0)

class BundlePreviewViewModel(
    private val audit: AuditRepository,
    private val bundle: Bundle?,
    private val controls: List<Control>,
    private val runner: BundleRunner,
    private val canWriteSettings: () -> Boolean = { false },
    /** Writes an unexpected stop to the app log; each control's own failure is logged by the change manager. */
    private val onError: (String) -> Unit = {},
    /** "Auto restore point before a bundle" (ADR 0018); on by default. */
    private val autoRestorePoint: () -> Boolean = { true },
) : ViewModel() {
    private val activity = MutableStateFlow(Activity())

    val uiState: StateFlow<BundlePreviewUiState> = combine(audit.state, activity) { load, act ->
        when (val s = toUi(load, bundle, controls, undoable = runner.undoable(controls.map { it.id }), canWriteSettings = canWriteSettings())) {
            is BundlePreviewUiState.Content -> s.copy(bundle = s.bundle.copy(busy = act.busy, message = act.message))
            else -> s
        }
    }.flowOn(Dispatchers.IO) // undoable() reads the snapshot store
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BundlePreviewUiState.Loading)

    fun retry() = audit.refresh()

    /** Applies the plan built from the latest audit, so the preview and the writes always agree. */
    fun apply() = run { snapshot ->
        val steps = plan(snapshot, controls, canWriteSettings())
        describeApply(runner.apply(steps, bundle?.title?.takeIf { autoRestorePoint() }), skipped = steps.count { it is BundleStep.Skip })
    }

    fun undo() = run { _ -> describeUndo(runner.undo(controls.map { it.id })) }

    private fun run(action: (AuditSnapshot) -> String) {
        val snapshot = (audit.state.value as? AuditLoad.Ready)?.snapshot ?: return
        if (activity.value.busy) return
        activity.value = activity.value.copy(busy = true, message = null)
        viewModelScope.launch {
            val message = withContext(Dispatchers.IO) {
                try {
                    action(snapshot)
                } catch (e: Exception) {
                    val why = e.message ?: e::class.simpleName.orEmpty()
                    onError(why)
                    "Stopped: $why"
                }
            }
            activity.value = Activity(busy = false, message = message, version = activity.value.version + 1)
            audit.refresh()
        }
    }

    companion object {
        fun plan(s: AuditSnapshot, controls: List<Control>, canWriteSettings: Boolean): List<BundleStep> = BundlePlanner.plan(
            controls,
            s.tier,
            // Controls for hardware this phone lacks are "Not on this device", not something to apply.
            available = s.findings.filter { it.reason != Evaluator.NO_HARDWARE }.map { it.control.id }.toSet(),
            passing = s.findings.filter { it.status == Status.PASS }.map { it.control.id }.toSet(),
            canWriteSettings = canWriteSettings,
            unset = s.findings.filter { it.value == null && it.status != Status.UNKNOWN }.map { it.control.id }.toSet(),
        )

        fun toUi(load: AuditLoad, bundle: Bundle?, controls: List<Control>, undoable: Int, canWriteSettings: Boolean): BundlePreviewUiState = when {
            bundle == null -> BundlePreviewUiState.Missing
            load is AuditLoad.Loading -> BundlePreviewUiState.Loading
            load is AuditLoad.Failed -> BundlePreviewUiState.Error(load.message)
            else -> {
                val s = (load as AuditLoad.Ready).snapshot
                val steps = plan(s, controls, canWriteSettings)
                fun row(step: BundleStep, note: String?) = BundleRowUi(
                    id = step.control.id,
                    title = step.control.title,
                    status = s.finding(step.control.id)?.status ?: Status.UNKNOWN,
                    note = note,
                    listId = (step.control.mechanism as? Mechanism.DomainList)?.list,
                )
                BundlePreviewUiState.Content(
                    BundlePreviewUi(
                        title = bundle.title,
                        summary = bundle.summary,
                        toApply = steps.filterIsInstance<BundleStep.Apply>().map { row(it, it.control.breaks?.let { b -> "May break: $b" }) },
                        done = steps.filterIsInstance<BundleStep.Done>().map { row(it, null) },
                        skipped = steps.filterIsInstance<BundleStep.Skip>().map { row(it, it.reason) },
                        undoable = undoable,
                        needsAccess = steps.any { it is BundleStep.Skip && it.reason == BundlePlanner.NEEDS_ACCESS },
                        needsShizuku = s.tier != Tier.SHIZUKU && steps.any { it is BundleStep.Skip && it.reason == BundlePlanner.NEEDS_SHIZUKU },
                    ),
                )
            }
        }

        fun describeApply(results: List<Pair<Control, ChangeResult>>, skipped: Int): String {
            if (results.isEmpty()) return "Nothing to apply."
            val verified = results.count { it.second is ChangeResult.Verified }
            val rejected = results.count { it.second is ChangeResult.Rejected }
            val failed = results.size - verified - rejected
            return listOfNotNull(
                "$verified of ${results.size} applied and verified",
                rejected.takeIf { it > 0 }?.let { "$it rejected by the system" },
                failed.takeIf { it > 0 }?.let { "$it not changed" },
                skipped.takeIf { it > 0 }?.let { "$it skipped" },
            ).joinToString(", ") + "."
        }

        fun describeUndo(results: Map<String, ChangeResult>): String {
            if (results.isEmpty()) return "Nothing to undo."
            val ok = results.values.count { it is ChangeResult.Verified }
            return when {
                ok == results.size -> if (ok == 1) "Undid 1 change." else "Undid $ok changes."
                else -> "Undid $ok of ${results.size} changes. See the App log for the rest."
            }
        }
    }
}

@Composable
fun BundlePreviewRoute(bundleId: String, nav: Navigator) {
    val container = appContainer()
    val vm = viewModel(key = "bundle-$bundleId") {
        val bundle = container.brandBundles.find { it.id == bundleId }
        BundlePreviewViewModel(
            container.audit, bundle, bundle?.let(container.catalogue::controlsOf).orEmpty(), container.bundles, container::canWriteSettings,
            onError = { why -> container.report(LogLevel.ERROR, "Bundle stopped", "${bundle?.title.orEmpty()}: $why") },
            autoRestorePoint = { container.settings.isOn(AppSettings.AUTO_RESTORE_POINT) },
        )
    }
    val state by vm.uiState.collectAsStateWithLifecycle()
    val gate = rememberChangeGate()
    ChangeGateDialog(gate)
    val count = (state as? BundlePreviewUiState.Content)?.bundle?.toApply?.size ?: 0
    val applyText = ConfirmText(
        if (count == 1) "Apply 1 change?" else "Apply $count changes?",
        (if (container.settings.isOn(AppSettings.AUTO_RESTORE_POINT)) "A restore point is saved first. " else "") +
            "You can undo the changes here or from the Audit log.",
        "Apply",
    )
    AppScaffold(title = (state as? BundlePreviewUiState.Content)?.bundle?.title ?: "Bundle", nav = nav) { padding ->
        BundlePreviewScreen(
            state = state,
            contentPadding = padding,
            onApply = { gate.run(applyText, Reauth.CHANGES, vm::apply) },
            onUndo = { gate.run(reauth = Reauth.CHANGES, action = vm::undo) },
            onRetry = vm::retry,
            onOpenControl = { nav.open(Route.ControlDetail(it)) },
            onOpenList = { nav.open(Route.DomainList(it)) },
            onOpenSetup = { nav.open(Route.Setup) },
        )
    }
}

@Composable
fun BundlePreviewScreen(
    state: BundlePreviewUiState,
    contentPadding: PaddingValues,
    onApply: () -> Unit,
    onUndo: () -> Unit,
    onRetry: () -> Unit,
    onOpenControl: (String) -> Unit,
    onOpenList: (String) -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    when (state) {
        BundlePreviewUiState.Loading -> LoadingState(modifier.padding(contentPadding))
        is BundlePreviewUiState.Error -> ErrorState(state.message, onRetry, modifier.padding(contentPadding))
        BundlePreviewUiState.Missing -> EmptyState("Bundle not found", "This bundle isn't in the catalogue.", modifier.padding(contentPadding))
        is BundlePreviewUiState.Content -> {
            val b = state.bundle
            LazyColumn(modifier, contentPadding = contentPadding) {
                item(key = "head") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s)) {
                        Text(b.summary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${b.toApply.size} to change, ${b.done.size} already hardened, ${b.skipped.size} left for you",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = spacing.s),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), modifier = Modifier.padding(top = spacing.m)) {
                            PrimaryButton(
                                if (b.toApply.isEmpty()) "Nothing to change" else if (b.toApply.size == 1) "Apply 1 change" else "Apply ${b.toApply.size} changes",
                                onApply,
                                enabled = b.toApply.isNotEmpty() && !b.busy,
                            )
                            if (b.undoable > 0) SecondaryButton("Undo ${b.undoable}", onUndo, enabled = !b.busy)
                        }
                        b.message?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(top = spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
                if (b.needsShizuku) {
                    item(key = "shizuku") {
                        InfoBanner("Start Shizuku and allow this app to include the package, app-op and sensor changes.", actionLabel = "Set up Shizuku", onAction = onOpenSetup)
                    }
                }
                if (b.needsAccess) {
                    item(key = "access") {
                        InfoBanner("The app needs secure settings access before it can change anything.", actionLabel = "Set up access", onAction = onOpenSetup)
                    }
                }
                section("apply", "Will change", b.toApply, onOpenControl, onOpenList)
                section("skip", "Left for you", b.skipped, onOpenControl, onOpenList)
                section("done", "Already hardened", b.done, onOpenControl, onOpenList)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    key: String,
    title: String,
    rows: List<BundleRowUi>,
    onOpenControl: (String) -> Unit,
    onOpenList: (String) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "$key-header") { SectionHeader(title) }
    items(rows, key = { "$key-${it.id}" }) { r ->
        StatusRow(
            headline = r.title,
            status = r.status,
            supporting = r.note,
            onClick = { if (r.listId != null) onOpenList(r.listId) else onOpenControl(r.id) },
        )
        RowDivider()
    }
}

@Preview(name = "Bundle light")
@Preview(name = "Bundle dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BundlePreviewPreview() = AppTheme {
    BundlePreviewScreen(
        state = BundlePreviewUiState.Content(
            BundlePreviewUi(
                title = "Recommended", summary = "Low-risk changes for most people.",
                toApply = listOf(BundleRowUi("adb.wireless.off", "Wireless debugging off", Status.FAIL, null)),
                done = listOf(BundleRowUi("net.auto-time", "Automatic time", Status.PASS, null)),
                skipped = listOf(BundleRowUi("pkg.rubin", "Disable Rubin", Status.UNKNOWN, BundlePlanner.NEEDS_SHIZUKU)),
                undoable = 1, needsAccess = false, message = "1 of 1 applied and verified.",
            ),
        ),
        contentPadding = PaddingValues(), onApply = {}, onUndo = {}, onRetry = {}, onOpenControl = {}, onOpenList = {}, onOpenSetup = {},
    )
}
