package hardening.app.ui.screens.overview

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hardening.app.data.AuditLoad
import hardening.app.data.AuditRepository
import hardening.app.data.AuditSnapshot
import hardening.app.ui.components.StatusDefaults
import hardening.core.Status
import hardening.core.Tier
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class CategorySummary(val id: String, val title: String, val detail: String, val count: String)

/** A one-tap preset (ADR 0015) offered on Overview; opening it shows the preview. */
@Immutable
data class BundleSummary(val id: String, val title: String, val summary: String, val size: Int)

sealed interface OverviewUiState {
    data object Loading : OverviewUiState
    data class Error(val message: String) : OverviewUiState
    @Immutable
    data class Content(
        val hardened: Int,
        val scored: Int,
        val caption: String,
        /** Items to fix or check across every category; the primary action opens them all on one page. */
        val attention: Int,
        /** Set only while access still needs setting up. */
        val accessNote: String?,
        val canChangeSettings: Boolean,
        val categories: List<CategorySummary>,
        val bundles: List<BundleSummary> = emptyList(),
    ) : OverviewUiState
}

class OverviewViewModel(private val audit: AuditRepository, private val bundles: List<BundleSummary> = emptyList()) : ViewModel() {
    val uiState: StateFlow<OverviewUiState> = audit.state
        .map { load -> toUi(load).let { if (it is OverviewUiState.Content) it.copy(bundles = bundles) else it } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState.Loading)

    fun retry() = audit.refresh()

    companion object {
        fun toUi(load: AuditLoad): OverviewUiState = when (load) {
            AuditLoad.Loading -> OverviewUiState.Loading
            is AuditLoad.Failed -> OverviewUiState.Error(load.message)
            is AuditLoad.Ready -> content(load.snapshot)
        }

        private fun content(s: AuditSnapshot): OverviewUiState.Content {
            val pass = s.findings.count { it.status == Status.PASS }
            val fail = s.findings.count { it.status == Status.FAIL }
            val manual = s.findings.count { it.status == Status.MANUAL }
            val unknown = s.findings.count { it.status == Status.UNKNOWN }
            val categories = s.files.mapNotNull { file ->
                val own = s.findingsIn(file.category).ifEmpty { return@mapNotNull null }
                val ownPass = own.count { it.status == Status.PASS }
                val ownScored = own.count { it.status == Status.PASS || it.status == Status.FAIL }
                CategorySummary(
                    id = file.category,
                    title = file.title,
                    detail = categoryDetail(own.count { it.status == Status.FAIL }, own.count { it.status == Status.MANUAL }, own.size),
                    count = if (ownScored == 0) "" else "$ownPass/$ownScored",
                )
            }
            val attention = s.findings.count { StatusDefaults.needsAttention(it.status) }
            return OverviewUiState.Content(
                hardened = pass,
                scored = pass + fail,
                // Spells out the Review count: fail + manual, so the numbers on screen add up.
                caption = buildList {
                    if (fail > 0) add("$fail not hardened")
                    if (manual > 0) add("$manual to check yourself")
                    if (unknown > 0) add("$unknown need more access to read")
                }.joinToString(", "),
                attention = attention,
                accessNote = "Read-only. The app can check settings but not change them.".takeIf { s.tier == Tier.NONE },
                canChangeSettings = s.tier != Tier.NONE,
                categories = categories,
            )
        }

        private fun categoryDetail(fail: Int, manual: Int, total: Int): String = when {
            fail == 0 && manual == 0 -> "$total checked, nothing to fix"
            else -> listOfNotNull(
                fail.takeIf { it > 0 }?.let { "$it not hardened" },
                manual.takeIf { it > 0 }?.let { "$it to check" },
            ).joinToString(", ")
        }
    }
}
