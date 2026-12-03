package sams.security.app.ui.screens.overview

import sams.security.app.ui.screens.setup.SetupFlow
import sams.security.privilege.ShizukuState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import sams.security.app.di.appContainer
import sams.security.app.ui.components.ErrorState
import sams.security.app.ui.components.InfoBanner
import sams.security.app.ui.components.LoadingState
import sams.security.app.ui.components.NavRow
import sams.security.app.ui.components.RowDivider
import sams.security.app.ui.components.ScoreHeader
import sams.security.app.ui.components.SectionHeader
import sams.security.app.ui.resolve
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.app.ui.theme.AppTheme
import sams.security.app.R
import androidx.compose.ui.res.stringResource

@Composable
fun OverviewRoute(nav: Navigator) {
    val container = appContainer()
    val audit = container.audit
    val vm = viewModel {
        // The brand's default bundle first, then from the smallest preset to the largest (Maximum last).
        val first = container.brand.defaultBundle
        val ordered = container.visibleBundles.sortedWith(compareBy({ it.id != first }, { it.controls.size }))
        OverviewViewModel(audit, container.shizuku.state, container::canWriteSettings, ordered.map { BundleSummary(it.id, it.title, it.summary, it.controls.size) })
    }
    val state by vm.uiState.collectAsStateWithLifecycle()
    AppScaffold(title = stringResource(R.string.app_name), nav = nav) { padding ->
        OverviewScreen(
            state = state,
            contentPadding = padding,
            onOpenCategory = { nav.open(Route.CategoryList(it)) },
            onOpenSetup = { needsShizuku -> nav.open(Route.SetupWizard(needsShizuku)) },
            onOpenReview = { nav.open(Route.Review) },
            onRetry = vm::retry,
            onOpenBundle = { nav.open(Route.BundlePreview(it)) },
        )
    }
}

@Composable
fun OverviewScreen(
    state: OverviewUiState,
    contentPadding: PaddingValues,
    onOpenCategory: (String) -> Unit,
    onOpenSetup: (needsShizuku: Boolean) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBundle: (String) -> Unit = {},
    onOpenReview: () -> Unit = {},
) {
    when (state) {
        OverviewUiState.Loading -> LoadingState(modifier.padding(contentPadding))
        is OverviewUiState.Error -> ErrorState(state.message, onRetry, modifier.padding(contentPadding))
        is OverviewUiState.Content -> LazyColumn(modifier, contentPadding = contentPadding) {
            item(key = "score") {
                ScoreHeader(
                    hardened = state.hardened,
                    scored = state.scored,
                    caption = state.caption.ifEmpty { null },
                    actionLabel = if (state.attention > 0) stringResource(R.string.overview_review_all, state.attention) else null,
                    onAction = if (state.attention > 0) onOpenReview else null,
                )
            }
            // Shown only while something is still to do; once access is granted it goes away.
            state.access?.let { note ->
                item(key = "access") {
                    InfoBanner(text = note.text.resolve(), actionLabel = note.action.resolve(), onAction = { onOpenSetup(note.needsShizuku) })
                }
            }
            if (state.bundles.isNotEmpty()) {
                item(key = "bundles-header") { SectionHeader(stringResource(R.string.overview_bundles_header)) }
                items(state.bundles, key = { "bundle-" + it.id }) { b ->
                    NavRow(headline = b.title, supporting = b.summary, trailing = "${b.size}", onClick = { onOpenBundle(b.id) })
                    RowDivider()
                }
            }
            item(key = "categories-header") { SectionHeader(stringResource(R.string.overview_categories_header)) }
            items(state.categories, key = { it.id }) { c ->
                NavRow(
                    headline = c.title,
                    supporting = c.detail,
                    trailing = c.count.ifEmpty { null },
                    onClick = { onOpenCategory(c.id) },
                )
                RowDivider()
            }
        }
    }
}

@Preview(name = "Overview light")
@Preview(name = "Overview dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OverviewPreview() = AppTheme {
    OverviewScreen(
        state = OverviewUiState.Content(
            hardened = 14, scored = 20, caption = "6 not hardened, 3 to check yourself", attention = 9,
            access = SetupFlow.overviewNote(canWriteSettings = false, shizuku = ShizukuState.NOT_INSTALLED),
            categories = listOf(
                CategorySummary("lock-screen", "Lock screen", "2 not hardened, 1 to check", "4/6"),
                CategorySummary("radios", "Radios and Wi-Fi", "5 checked, nothing to fix", "5/5"),
            ),
        ),
        contentPadding = PaddingValues(), onOpenCategory = {}, onOpenSetup = { _ -> }, onRetry = {},
    )
}
