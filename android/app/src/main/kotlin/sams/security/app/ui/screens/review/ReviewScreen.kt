package sams.security.app.ui.screens.review

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.app.ui.resolve
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import sams.security.app.data.AuditLoad
import sams.security.app.data.AuditRepository
import sams.security.app.di.appContainer
import sams.security.app.ui.catalogue.CatalogueMapper
import sams.security.app.ui.catalogue.CatalogueItemRow
import sams.security.app.ui.catalogue.ItemUi
import sams.security.app.ui.components.EmptyState
import sams.security.app.ui.components.ErrorState
import sams.security.app.ui.components.LoadingState
import sams.security.app.ui.components.RowDivider
import sams.security.app.ui.components.SectionHeader
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.core.Status
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One group on the Review page, e.g. "Not hardened" with its items from every category. */
@Immutable
data class ReviewSection(val title: UiText, val items: List<ItemUi>)

sealed interface ReviewUiState {
    data object Loading : ReviewUiState
    data class Error(val message: String) : ReviewUiState
    @Immutable
    data class Content(val sections: List<ReviewSection>) : ReviewUiState
}

/** Everything that needs fixing or checking, across all categories, so nothing hides in a category. */
class ReviewViewModel(private val audit: AuditRepository) : ViewModel() {
    val uiState: StateFlow<ReviewUiState> = audit.state
        .map(::toUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReviewUiState.Loading)

    fun retry() = audit.refresh()

    companion object {
        fun toUi(load: AuditLoad): ReviewUiState = when (load) {
            AuditLoad.Loading -> ReviewUiState.Loading
            is AuditLoad.Failed -> ReviewUiState.Error(load.message)
            is AuditLoad.Ready -> {
                // Keep the category order of the Overview within each group.
                val order = load.snapshot.files.map { it.category }
                fun group(status: Status, @StringRes title: Int) = load.snapshot.findings
                    .filter { it.status == status }
                    .sortedBy { order.indexOf(it.control.category) }
                    .map(CatalogueMapper::toItem)
                    .takeIf { it.isNotEmpty() }
                    ?.let { ReviewSection(UiText.res(title, it.size), it) }
                ReviewUiState.Content(
                    listOfNotNull(
                        group(Status.FAIL, R.string.review_section_not_hardened),
                        group(Status.MANUAL, R.string.review_section_check_yourself),
                    ),
                )
            }
        }
    }
}

@Composable
fun ReviewRoute(nav: Navigator) {
    val audit = appContainer().audit
    val vm = viewModel { ReviewViewModel(audit) }
    val state by vm.uiState.collectAsStateWithLifecycle()
    AppScaffold(title = stringResource(R.string.review_title), nav = nav) { padding ->
        ReviewScreen(state, padding, onOpenControl = { nav.open(Route.ControlDetail(it)) }, onRetry = vm::retry)
    }
}

@Composable
fun ReviewScreen(
    state: ReviewUiState,
    contentPadding: PaddingValues,
    onOpenControl: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        ReviewUiState.Loading -> LoadingState(modifier.padding(contentPadding))
        is ReviewUiState.Error -> ErrorState(state.message, onRetry, modifier.padding(contentPadding))
        is ReviewUiState.Content -> if (state.sections.isEmpty()) {
            EmptyState(stringResource(R.string.review_empty_title), stringResource(R.string.review_empty_body), modifier.padding(contentPadding))
        } else {
            LazyColumn(modifier, contentPadding = contentPadding) {
                // Lazy keys must be saveable, so the header is keyed by its position, not its UiText title.
                state.sections.forEachIndexed { index, section ->
                    item(key = "header-$index") { SectionHeader(section.title.resolve()) }
                    items(section.items, key = { it.id }) { item ->
                        CatalogueItemRow(item, onOpen = onOpenControl)
                        RowDivider()
                    }
                }
            }
        }
    }
}
