package hardening.app.ui.screens.control

import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hardening.app.data.AuditLoad
import hardening.app.data.AuditRepository
import hardening.core.Confidence
import hardening.core.Confirmations
import hardening.core.Evaluator
import hardening.core.Finding
import hardening.core.Mechanism
import hardening.core.Status
import hardening.core.Tier
import hardening.core.ValueText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class ControlDetailUi(
    val title: String,
    val summary: String,
    val status: Status,
    val reason: String,
    val currentValue: String?,
    val hardenedValue: String?,
    val risk: String,
    val breaks: String?,
    val access: String,
    val confidence: String,
    val sources: List<String>,
    /** Settings screen action, when the catalogue names one. */
    val settingsAction: String?,
    /** Domain list to export, for a `domain-list` control. */
    val listId: String? = null,
    val details: String? = null,
    val pros: List<String> = emptyList(),
    val cons: List<String> = emptyList(),
    /** Pickable hardened values as (raw, readable) pairs, e.g. ("30000", "30 seconds"). */
    val options: List<Pair<String, String>> = emptyList(),
    /** The raw value on the device, to preselect a matching option. */
    val currentRaw: String? = null,
    /** Shows state only: no switch and no Settings button. */
    val reportOnly: Boolean = false,
    /** The phone lacks the hardware this needs: nothing to change, so no switch and no Settings button. */
    val unavailable: Boolean = false,
    /** Settings-only: whether the user has said they changed it (ADR 0007). */
    val confirm: ConfirmUi = ConfirmUi.NOT_CONFIRMABLE,
)

enum class ConfirmUi { NOT_CONFIRMABLE, UNCONFIRMED, CONFIRMED, CONFIRM_AGAIN }

sealed interface ControlDetailUiState {
    data object Loading : ControlDetailUiState
    data class Error(val message: String) : ControlDetailUiState
    data object Missing : ControlDetailUiState
    data class Content(val control: ControlDetailUi) : ControlDetailUiState
}

class ControlDetailViewModel(private val audit: AuditRepository, private val controlId: String) : ViewModel() {
    val uiState: StateFlow<ControlDetailUiState> = audit.state
        .map { toUi(it, controlId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ControlDetailUiState.Loading)

    fun retry() = audit.refresh()

    companion object {
        fun toUi(load: AuditLoad, controlId: String): ControlDetailUiState = when (load) {
            AuditLoad.Loading -> ControlDetailUiState.Loading
            is AuditLoad.Failed -> ControlDetailUiState.Error(load.message)
            is AuditLoad.Ready -> load.snapshot.finding(controlId)?.let { ControlDetailUiState.Content(detail(it)) }
                ?: ControlDetailUiState.Missing
        }

        private fun detail(f: Finding): ControlDetailUi {
            val c = f.control
            val intent = (c.mechanism as? Mechanism.Intent) ?: (c.fallback as? Mechanism.Intent)
            return ControlDetailUi(
                title = c.title,
                summary = c.summary,
                status = f.status,
                reason = ValueText.comparison(c, f.value) ?: f.reason,
                currentValue = f.value?.let { ValueText.label(c, it) },
                hardenedValue = ValueText.target(c),
                risk = c.risk.name.lowercase().replaceFirstChar { it.uppercase() },
                breaks = c.breaks,
                access = when (c.tier) {
                    Tier.NONE -> "No special access needed"
                    Tier.WRITE_SECURE_SETTINGS -> "This app, after a one-time setup from a computer"
                    Tier.SHIZUKU -> "This app, while the Shizuku helper app is running"
                    Tier.SETTINGS_UI -> "Only you, in your phone's Settings app"
                },
                confidence = when (c.confidence) { Confidence.VERIFIED -> "Confirmed on real phones"; Confidence.PARTIAL -> "Partly confirmed"; Confidence.UNVERIFIED -> "Not confirmed yet" },
                sources = c.sources,
                settingsAction = intent?.action ?: if (intent != null) Settings.ACTION_SETTINGS else null,
                listId = (c.mechanism as? Mechanism.DomainList)?.list,
                details = c.details,
                pros = c.pros,
                cons = c.cons,
                options = c.options.map { it to ValueText.label(c, it) },
                currentRaw = f.value,
                reportOnly = c.tier == Tier.NONE && c.hardened == null && c.mechanism !is Mechanism.DomainList,
                unavailable = f.reason == Evaluator.NO_HARDWARE,
                confirm = when {
                    !Confirmations.confirmable(f) -> ConfirmUi.NOT_CONFIRMABLE
                    f.reason == Confirmations.CONFIRMED -> ConfirmUi.CONFIRMED
                    f.reason == Confirmations.CONFIRM_AGAIN -> ConfirmUi.CONFIRM_AGAIN
                    else -> ConfirmUi.UNCONFIRMED
                },
            )
        }
    }
}
