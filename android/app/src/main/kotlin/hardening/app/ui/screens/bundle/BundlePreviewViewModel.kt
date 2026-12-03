package hardening.app.ui.screens.bundle

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hardening.app.data.AuditLoad
import hardening.app.data.AuditRepository
import hardening.app.data.AuditSnapshot
import hardening.core.Bundle
import hardening.core.Control
import hardening.core.Evaluator
import hardening.core.Mechanism
import hardening.core.Status
import hardening.core.Tier
import hardening.store.BundlePlanner
import hardening.store.BundleRunner
import hardening.store.BundleStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import hardening.app.ui.ChangeMessages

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

/** [version] goes up after every run so the state emits again, and `undoable` is re-read, even when the message is the same. */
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
        ChangeMessages.bundleApplied(runner.apply(steps, bundle?.title?.takeIf { autoRestorePoint() }), skipped = steps.count { it is BundleStep.Skip })
    }

    fun undo() = run { _ -> ChangeMessages.bundleUndone(runner.undo(controls.map { it.id })) }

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
    }
}
