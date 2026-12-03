package sams.security.app.data

import sams.security.core.Confirmation
import sams.security.core.Confirmations
import sams.security.core.Control
import sams.security.core.ControlFile
import sams.security.core.Evaluator
import sams.security.core.Finding
import sams.security.core.StateSource
import sams.security.core.Tier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** One read of the device: what can be shown here and how each control scores. */
data class AuditSnapshot(val tier: Tier, val files: List<ControlFile>, val findings: List<Finding>) {
    fun finding(controlId: String): Finding? = findings.firstOrNull { it.control.id == controlId }
    fun file(categoryId: String): ControlFile? = files.firstOrNull { it.category == categoryId }
    fun findingsIn(categoryId: String): List<Finding> = findings.filter { it.control.category == categoryId }
}

sealed interface AuditLoad {
    data object Loading : AuditLoad
    data class Failed(val message: String) : AuditLoad
    data class Ready(val snapshot: AuditSnapshot) : AuditLoad
}

/**
 * Shared, read-only audit state. Screens observe [state]; the activity calls [refresh] when the
 * user returns, because they may have changed something in Settings.
 */
class AuditRepository(
    private val files: () -> List<ControlFile>,
    private val visibleControls: () -> List<Control>,
    private val stateSource: StateSource,
    private val tier: () -> Tier,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    /** The user's confirmations of Settings-only controls, and this build's fingerprint (ADR 0007). */
    private val confirmations: () -> Map<String, Confirmation> = { emptyMap() },
    private val fingerprint: String = "",
) {
    private val mutableState = MutableStateFlow<AuditLoad>(AuditLoad.Loading)
    val state: StateFlow<AuditLoad> = mutableState.asStateFlow()

    private var running: Job? = null

    /** Starts a fresh read and cancels any older one, so a slow earlier read never overwrites a newer result. */
    fun refresh() {
        running?.cancel()
        running = scope.launch(dispatcher) {
            val next = try {
                val findings = Confirmations.annotate(Evaluator.evaluate(visibleControls(), stateSource), confirmations(), fingerprint)
                AuditLoad.Ready(AuditSnapshot(tier(), files(), findings))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                AuditLoad.Failed(e.message?.lineSequence()?.firstOrNull() ?: "The bundled catalogue could not be read.")
            } catch (e: Exception) {
                // e.g. SecurityException from an OEM build: show the error state, never crash.
                AuditLoad.Failed("Some settings could not be read on this device.")
            }
            ensureActive()
            mutableState.value = next
        }
    }
}
