package sams.security.app.ui.screens.category

import androidx.compose.ui.res.stringResource
import sams.security.app.R
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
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
import sams.security.app.ui.components.StatusDefaults
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.app.ui.theme.AppTheme
import sams.security.core.Status
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface CategoryListUiState {
    data object Loading : CategoryListUiState
    data class Error(val message: String) : CategoryListUiState
    data object Missing : CategoryListUiState
    @Immutable
    data class Content(val title: String, val items: List<ItemUi>) : CategoryListUiState
}

/** One generic screen for every category: a new category in the JSON needs no code. */
class CategoryListViewModel(private val audit: AuditRepository, private val categoryId: String) : ViewModel() {
    val uiState: StateFlow<CategoryListUiState> = audit.state
        .map { toUi(it, categoryId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryListUiState.Loading)

    fun retry() = audit.refresh()

    companion object {
        fun toUi(load: AuditLoad, categoryId: String): CategoryListUiState = when (load) {
            AuditLoad.Loading -> CategoryListUiState.Loading
            is AuditLoad.Failed -> CategoryListUiState.Error(load.message)
            is AuditLoad.Ready -> {
                val file = load.snapshot.file(categoryId)
                val own = load.snapshot.findingsIn(categoryId)
                if (file == null || own.isEmpty()) CategoryListUiState.Missing
                else CategoryListUiState.Content(
                    title = file.title,
                    items = own.sortedBy { StatusDefaults.attentionOrder.indexOf(it.status) }.map(CatalogueMapper::toItem),
                )
            }
        }
    }
}

@Composable
fun CategoryListRoute(categoryId: String, nav: Navigator) {
    val audit = appContainer().audit
    val vm = viewModel { CategoryListViewModel(audit, categoryId) }
    val state by vm.uiState.collectAsStateWithLifecycle()
    AppScaffold(title = (state as? CategoryListUiState.Content)?.title ?: stringResource(R.string.category_fallback_title), nav = nav) { padding ->
        CategoryListScreen(state, padding, onOpenControl = { nav.open(Route.ControlDetail(it)) }, onRetry = vm::retry)
    }
}

@Composable
fun CategoryListScreen(
    state: CategoryListUiState,
    contentPadding: PaddingValues,
    onOpenControl: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        CategoryListUiState.Loading -> LoadingState(modifier.padding(contentPadding))
        is CategoryListUiState.Error -> ErrorState(state.message, onRetry, modifier.padding(contentPadding))
        CategoryListUiState.Missing -> EmptyState(
            stringResource(R.string.category_missing_title),
            stringResource(R.string.category_missing_body),
            modifier.padding(contentPadding),
        )
        is CategoryListUiState.Content -> LazyColumn(modifier, contentPadding = contentPadding) {
            items(state.items, key = { it.id }) { item ->
                CatalogueItemRow(item, onOpen = onOpenControl)
                RowDivider()
            }
        }
    }
}

@Preview(name = "Category light")
@Preview(name = "Category dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CategoryPreview() = AppTheme {
    CategoryListScreen(
        state = CategoryListUiState.Content(
            "Debugging and installs",
            listOf(
                ItemUi.Setting("adb", "USB debugging", "Lets a connected computer control the phone.", Status.FAIL),
                ItemUi.SystemScreen("unknown-sources", "Install unknown apps", "Which apps may install other apps.", Status.MANUAL),
                ItemUi.Setting("dev-options", "Developer options", "Hidden settings for app developers.", Status.PASS),
                ItemUi.Privileged("verify", "Verify apps over USB", "Scans apps installed from a computer.", Status.UNKNOWN),
            ),
        ),
        contentPadding = PaddingValues(), onOpenControl = {}, onRetry = {},
    )
}
