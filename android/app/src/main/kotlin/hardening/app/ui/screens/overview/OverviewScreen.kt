package hardening.app.ui.screens.overview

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
import hardening.app.di.appContainer
import hardening.app.ui.components.ErrorState
import hardening.app.ui.components.InfoBanner
import hardening.app.ui.components.LoadingState
import hardening.app.ui.components.NavRow
import hardening.app.ui.components.RowDivider
import hardening.app.ui.components.ScoreHeader
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.navigation.Route
import hardening.app.ui.theme.AppTheme
import hardening.app.R
import androidx.compose.ui.res.stringResource

@Composable
fun OverviewRoute(nav: Navigator) {
    val container = appContainer()
    val audit = container.audit
    val vm = viewModel {
        // The brand's default bundle first, then from the smallest preset to the largest (Maximum last).
        val first = container.brand.defaultBundle
        val ordered = container.brandBundles.sortedWith(compareBy({ it.id != first }, { it.controls.size }))
        OverviewViewModel(audit, ordered.map { BundleSummary(it.id, it.title, it.summary, it.controls.size) })
    }
    val state by vm.uiState.collectAsStateWithLifecycle()
    AppScaffold(title = stringResource(R.string.app_name), nav = nav) { padding ->
        OverviewScreen(
            state = state,
            contentPadding = padding,
            onOpenCategory = { nav.open(Route.CategoryList(it)) },
            onOpenSetup = { nav.open(Route.Setup) },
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
    onOpenSetup: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBundle: (String) -> Unit = {},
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
                    actionLabel = if (state.attentionCategory != null) "Review ${state.attention} items" else null,
                    onAction = state.attentionCategory?.let { id -> { onOpenCategory(id) } },
                )
            }
            item(key = "access") {
                InfoBanner(
                    text = state.accessNote,
                    actionLabel = if (state.canChangeSettings) null else "Set up access",
                    onAction = if (state.canChangeSettings) null else onOpenSetup,
                )
            }
            if (state.bundles.isNotEmpty()) {
                item(key = "bundles-header") { SectionHeader("Apply a bundle") }
                items(state.bundles, key = { "bundle-" + it.id }) { b ->
                    NavRow(headline = b.title, supporting = b.summary, trailing = "${b.size}", onClick = { onOpenBundle(b.id) })
                    RowDivider()
                }
            }
            item(key = "categories-header") { SectionHeader("Categories") }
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
            hardened = 14, scored = 20, caption = "3 to check in Settings", attention = 9, attentionCategory = "lock-screen",
            accessNote = "Read-only. The app can check settings but not change them.", canChangeSettings = false,
            categories = listOf(
                CategorySummary("lock-screen", "Lock screen", "2 not hardened · 1 to check", "4/6"),
                CategorySummary("radios", "Radios and Wi-Fi", "5 checked, nothing to fix", "5/5"),
            ),
        ),
        contentPadding = PaddingValues(), onOpenCategory = {}, onOpenSetup = {}, onRetry = {},
    )
}
