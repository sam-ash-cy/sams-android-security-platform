package sams.security.app.ui.screens.bundle

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sams.security.app.data.AuditLoad
import sams.security.app.data.AuditRepository
import sams.security.app.data.AuditSnapshot
import sams.security.core.Bundle
import sams.security.core.Control
import sams.security.core.Evaluator
import sams.security.core.Mechanism
import sams.security.core.Status
import sams.security.core.Tier
import sams.security.core.ValueText
import sams.security.store.BundlePlanner
import sams.security.store.BundleRunner
import sams.security.store.BundleStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sams.security.app.ui.ChangeMessages
import sams.security.app.R
import sams.security.app.ui.UiText

/**
 * One control in the preview. [listId] is set for a domain list, which opens its export page. [note] is the app's
 * own "May break" line, or a skip reason from `:shared:store` as [UiText.Raw].
 */
@Immutable
data class BundleRowUi(val id: String, val title: String, val status: Status, val note: UiText?, val listId: String? = null)

@Immutable
data class BundlePreviewUi(
    val title: String,
    val summary: String,
    val toApply: List<BundleRowUi>,
    val done: List<BundleRowUi>,
    val skipped: List<BundleRowUi>,
    /** Changes this bundle made that Undo can restore; changes made by hand aren't counted. */
    val undoable: Int,
    val needsAccess: Boolean,
    /** Some controls would be applied once Shizuku is running. */
    val needsShizuku: Boolean = false,
    val busy: Boolean = false,
    val message: UiText? = null,
)

sealed interface BundlePreviewUiState {
    data object Loading : BundlePreviewUiState
    data class Error(val message: String) : BundlePreviewUiState
    data object Missing : BundlePreviewUiState
    data class Content(val bundle: BundlePreviewUi) : BundlePreviewUiState
}

/** [version] goes up after every run so the state emits again, and `undoable` is re-read, even when the message is the same. */
private data class RunState(val busy: Boolean = false, val message: UiText? = null, val version: Int = 0)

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
    /** Options an imported profile picked (ADR 0010 Update M6). */
    private val choices: Map<String, String> = emptyMap(),
) : ViewModel() {
    private val runState = MutableStateFlow(RunState())

    val uiState: StateFlow<BundlePreviewUiState> = combine(audit.state, runState) { load, act ->
        when (val s = toUi(load, bundle, controls, undoable = bundle?.let { runner.undoable(it.id) } ?: 0, canWriteSettings = canWriteSettings(), choices = choices)) {
            is BundlePreviewUiState.Content -> s.copy(bundle = s.bundle.copy(busy = act.busy, message = act.message))
            else -> s
        }
    }.flowOn(Dispatchers.IO) // undoable() reads the snapshot store
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BundlePreviewUiState.Loading)

    fun retry() = audit.refresh()

    /** Applies the plan built from the latest audit, so the preview and the writes always agree. */
    fun applyBundle() = launchChange { snapshot ->
        val steps = plan(snapshot, controls, canWriteSettings(), choices)
        ChangeMessages.bundleApplied(runner.apply(steps, bundle?.title?.takeIf { autoRestorePoint() }, bundle?.id), skipped = steps.count { it is BundleStep.Skip })
    }

    fun undoBundle() = launchChange { _ -> ChangeMessages.bundleUndone(bundle?.let { runner.undo(it.id) }.orEmpty()) }

    private fun launchChange(action: (AuditSnapshot) -> UiText) {
        val snapshot = (audit.state.value as? AuditLoad.Ready)?.snapshot ?: return
        if (runState.value.busy) return
        runState.value = runState.value.copy(busy = true, message = null)
        viewModelScope.launch {
            val message = withContext(Dispatchers.IO) {
                try {
                    action(snapshot)
                } catch (e: Exception) {
                    val why = e.message ?: e::class.simpleName.orEmpty()
                    onError(why)
                    UiText.res(R.string.bundle_stopped, why)
                }
            }
            runState.value = RunState(busy = false, message = message, version = runState.value.version + 1)
            audit.refresh()
        }
    }

    companion object {
        /** An imported profile's option is shown, so the user sees the value they confirm, not only the control. */
        private fun applyNote(step: BundleStep.Apply): UiText? {
            val choice = step.choice?.let { ValueText.label(step.control, it) }
            val breaks = step.control.breaks
            return when {
                choice != null && breaks != null -> UiText.res(R.string.bundle_set_to_may_break, choice, breaks)
                choice != null -> UiText.res(R.string.bundle_set_to, choice)
                breaks != null -> UiText.res(R.string.bundle_may_break, breaks)
                else -> null
            }
        }

        fun plan(s: AuditSnapshot, controls: List<Control>, canWriteSettings: Boolean, choices: Map<String, String> = emptyMap()): List<BundleStep> = BundlePlanner.plan(
            controls,
            s.tier,
            // Controls for hardware this phone lacks are "Not on this device", not something to apply.
            available = s.findings.filter { it.reason != Evaluator.NO_HARDWARE }.map { it.control.id }.toSet(),
            passing = s.findings.filter { it.status == Status.PASS }.map { it.control.id }.toSet(),
            canWriteSettings = canWriteSettings,
            unset = s.findings.filter { it.value == null && it.status != Status.UNKNOWN }.map { it.control.id }.toSet(),
            choices = choices,
        )

        fun toUi(
            load: AuditLoad, bundle: Bundle?, controls: List<Control>, undoable: Int, canWriteSettings: Boolean,
            choices: Map<String, String> = emptyMap(),
        ): BundlePreviewUiState = when {
            bundle == null -> BundlePreviewUiState.Missing
            load is AuditLoad.Loading -> BundlePreviewUiState.Loading
            load is AuditLoad.Failed -> BundlePreviewUiState.Error(load.message)
            else -> {
                val s = (load as AuditLoad.Ready).snapshot
                val steps = plan(s, controls, canWriteSettings, choices)
                fun row(step: BundleStep, note: UiText?) = BundleRowUi(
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
                        toApply = steps.filterIsInstance<BundleStep.Apply>().map { row(it, applyNote(it)) },
                        done = steps.filterIsInstance<BundleStep.Done>().map { row(it, null) },
                        skipped = steps.filterIsInstance<BundleStep.Skip>().map { row(it, UiText.Raw(it.reason)) },
                        undoable = undoable,
                        needsAccess = steps.any { it is BundleStep.Skip && it.reason == BundlePlanner.NEEDS_ACCESS },
                        needsShizuku = s.tier != Tier.SHIZUKU && steps.any { it is BundleStep.Skip && it.reason == BundlePlanner.NEEDS_SHIZUKU },
                    ),
                )
            }
        }
    }
}
