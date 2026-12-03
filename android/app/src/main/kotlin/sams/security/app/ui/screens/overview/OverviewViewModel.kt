package sams.security.app.ui.screens.overview

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sams.security.app.data.AuditLoad
import sams.security.app.data.AuditRepository
import sams.security.app.data.AuditSnapshot
import sams.security.app.ui.components.StatusDefaults
import sams.security.app.ui.screens.setup.AccessNote
import sams.security.app.ui.screens.setup.SetupFlow
import sams.security.core.Status
import sams.security.privilege.ShizukuState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
        /** Set only while access still needs setting up, or Shizuku has stopped after setup. */
        val access: AccessNote?,
        val categories: List<CategorySummary>,
        val bundles: List<BundleSummary> = emptyList(),
    ) : OverviewUiState
}

class OverviewViewModel(
    private val audit: AuditRepository,
    shizuku: StateFlow<ShizukuState>,
    private val canWriteSettings: () -> Boolean,
    private val bundles: List<BundleSummary> = emptyList(),
) : ViewModel() {
    // The audit re-runs on every resume, so a grant made elsewhere updates the banner too.
    val uiState: StateFlow<OverviewUiState> = combine(audit.state, shizuku) { load, sh ->
        toUi(load, canWriteSettings(), sh).let { if (it is OverviewUiState.Content) it.copy(bundles = bundles) else it }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState.Loading)

    fun retry() = audit.refresh()

    companion object {
        fun toUi(load: AuditLoad, canWriteSettings: Boolean, shizuku: ShizukuState): OverviewUiState = when (load) {
            AuditLoad.Loading -> OverviewUiState.Loading
            is AuditLoad.Failed -> OverviewUiState.Error(load.message)
            is AuditLoad.Ready -> content(load.snapshot, SetupFlow.overviewNote(canWriteSettings, shizuku))
        }

        private fun content(s: AuditSnapshot, access: AccessNote?): OverviewUiState.Content {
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
                access = access,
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
