package sams.security.app.ui.screens.control

import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sams.security.app.data.AuditLoad
import sams.security.app.data.AuditRepository
import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.core.Confidence
import sams.security.core.Confirmations
import sams.security.core.Evaluator
import sams.security.core.Finding
import sams.security.core.Mechanism
import sams.security.core.Risk
import sams.security.core.Status
import sams.security.core.Tier
import sams.security.core.ValueText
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
    val risk: UiText,
    val breaks: String?,
    val access: UiText,
    val confidence: UiText,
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
                risk = UiText.res(
                    when (c.risk) { Risk.LOW -> R.string.control_risk_low; Risk.MEDIUM -> R.string.control_risk_medium; Risk.HIGH -> R.string.control_risk_high },
                ),
                breaks = c.breaks,
                access = UiText.res(
                    when (c.tier) {
                        Tier.NONE -> R.string.control_access_none
                        Tier.WRITE_SECURE_SETTINGS -> R.string.control_access_secure_settings
                        Tier.SHIZUKU -> R.string.control_access_shizuku
                        Tier.SETTINGS_UI -> R.string.control_access_settings_ui
                    },
                ),
                confidence = UiText.res(
                    when (c.confidence) {
                        Confidence.VERIFIED -> R.string.control_confidence_verified
                        Confidence.PARTIAL -> R.string.control_confidence_partial
                        Confidence.UNVERIFIED -> R.string.control_confidence_unverified
                    },
                ),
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
