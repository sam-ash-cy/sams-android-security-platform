package sams.security.app.ui.screens.bundle

import androidx.annotation.StringRes
import sams.security.app.ui.components.ChangeGateDialog
import sams.security.app.ui.components.ConfirmText
import sams.security.app.ui.components.Reauth
import sams.security.app.ui.components.rememberChangeGate
import sams.security.app.ui.components.PrimaryButton
import sams.security.app.ui.components.SecondaryButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import sams.security.app.di.appContainer
import sams.security.app.ui.components.EmptyState
import sams.security.app.ui.components.ErrorState
import sams.security.app.ui.components.InfoBanner
import sams.security.app.ui.components.LoadingState
import sams.security.app.ui.components.RowDivider
import sams.security.app.ui.components.SectionHeader
import sams.security.app.ui.components.StatusRow
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.app.ui.theme.AppTheme
import sams.security.app.ui.theme.LocalSpacing
import sams.security.core.Bundle
import sams.security.core.Status
import sams.security.store.BundlePlanner
import sams.security.core.AppSettings
import sams.security.store.LogLevel
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.app.ui.resolve

@Composable
fun BundlePreviewRoute(bundleId: String, nav: Navigator) {
    val container = appContainer()
    val vm = viewModel(key = "bundle-$bundleId") {
        // An imported profile previews like a bundle, with the options the file picked.
        val imported = container.importedProfile?.takeIf { it.bundle.id == bundleId }
        val bundle = imported?.bundle ?: container.visibleBundles.find { it.id == bundleId }
        BundlePreviewViewModel(
            container.audit, bundle, bundle?.let(container.catalogue::controlsOf).orEmpty(), container.bundles, container::canWriteSettings,
            onError = { why -> container.log.report(LogLevel.ERROR, "Bundle stopped", "${bundle?.title.orEmpty()}: $why") },
            autoRestorePoint = { container.settings.isOn(AppSettings.AUTO_RESTORE_POINT) },
            choices = imported?.choices.orEmpty(),
        )
    }
    val state by vm.uiState.collectAsStateWithLifecycle()
    val gate = rememberChangeGate()
    ChangeGateDialog(gate)
    val count = (state as? BundlePreviewUiState.Content)?.bundle?.toApply?.size ?: 0
    val applyText = ConfirmText(
        pluralStringResource(R.plurals.bundle_apply_confirm_title, count, count),
        stringResource(
            if (container.settings.isOn(AppSettings.AUTO_RESTORE_POINT)) R.string.bundle_apply_confirm_body_restore_point
            else R.string.bundle_apply_confirm_body,
        ),
        stringResource(R.string.action_apply),
    )
    AppScaffold(title = (state as? BundlePreviewUiState.Content)?.bundle?.title ?: stringResource(R.string.bundle_fallback_title), nav = nav) { padding ->
        BundlePreviewScreen(
            state = state,
            contentPadding = padding,
            onApply = { gate.run(applyText, Reauth.CHANGES, vm::applyBundle) },
            onUndo = { gate.run(reauth = Reauth.CHANGES, action = vm::undoBundle) },
            onRetry = vm::retry,
            onOpenControl = { nav.open(Route.ControlDetail(it)) },
            onOpenList = { nav.open(Route.DomainList(it)) },
            onOpenSetup = { needsShizuku -> nav.open(Route.SetupWizard(needsShizuku)) },
        )
    }
}

@Composable
fun BundlePreviewScreen(
    state: BundlePreviewUiState,
    contentPadding: PaddingValues,
    onApply: () -> Unit,
    onUndo: () -> Unit,
    onRetry: () -> Unit,
    onOpenControl: (String) -> Unit,
    onOpenList: (String) -> Unit,
    onOpenSetup: (needsShizuku: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    when (state) {
        BundlePreviewUiState.Loading -> LoadingState(modifier.padding(contentPadding))
        is BundlePreviewUiState.Error -> ErrorState(state.message, onRetry, modifier.padding(contentPadding))
        BundlePreviewUiState.Missing -> EmptyState(stringResource(R.string.bundle_missing_title), stringResource(R.string.bundle_missing_body), modifier.padding(contentPadding))
        is BundlePreviewUiState.Content -> {
            val b = state.bundle
            LazyColumn(modifier, contentPadding = contentPadding) {
                item(key = "head") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s)) {
                        Text(b.summary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            pluralStringResource(R.plurals.bundle_counts, b.toApply.size, b.toApply.size, b.done.size, b.skipped.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = spacing.s),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), modifier = Modifier.padding(top = spacing.m)) {
                            PrimaryButton(
                                if (b.toApply.isEmpty()) stringResource(R.string.bundle_nothing_to_change)
                                else pluralStringResource(R.plurals.bundle_apply_changes, b.toApply.size, b.toApply.size),
                                onApply,
                                enabled = b.toApply.isNotEmpty() && !b.busy,
                            )
                            if (b.undoable > 0) SecondaryButton(stringResource(R.string.bundle_undo_count, b.undoable), onUndo, enabled = !b.busy)
                        }
                        b.message?.let {
                            Text(
                                it.resolve(),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(top = spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
                if (b.needsShizuku) {
                    item(key = "shizuku") {
                        InfoBanner(stringResource(R.string.bundle_needs_shizuku), actionLabel = stringResource(R.string.bundle_set_up_shizuku), onAction = { onOpenSetup(true) })
                    }
                }
                if (b.needsAccess) {
                    item(key = "access") {
                        InfoBanner(stringResource(R.string.bundle_needs_access), actionLabel = stringResource(R.string.setup_set_up_access), onAction = { onOpenSetup(false) })
                    }
                }
                section("apply", R.string.bundle_will_change, b.toApply, onOpenControl, onOpenList)
                section("skip", R.string.bundle_left_for_you, b.skipped, onOpenControl, onOpenList)
                section("done", R.string.bundle_already_hardened, b.done, onOpenControl, onOpenList)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    key: String,
    @StringRes title: Int,
    rows: List<BundleRowUi>,
    onOpenControl: (String) -> Unit,
    onOpenList: (String) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "$key-header") { SectionHeader(stringResource(title)) }
    items(rows, key = { "$key-${it.id}" }) { r ->
        StatusRow(
            headline = r.title,
            status = r.status,
            supporting = r.note?.resolve(),
            onClick = { if (r.listId != null) onOpenList(r.listId) else onOpenControl(r.id) },
        )
        RowDivider()
    }
}

@Preview(name = "Bundle light")
@Preview(name = "Bundle dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BundlePreviewPreview() = AppTheme {
    BundlePreviewScreen(
        state = BundlePreviewUiState.Content(
            BundlePreviewUi(
                title = "Recommended", summary = "Low-risk changes for most people.",
                toApply = listOf(BundleRowUi("adb.wireless.off", "Wireless debugging off", Status.FAIL, null)),
                done = listOf(BundleRowUi("net.auto-time", "Automatic time", Status.PASS, null)),
                skipped = listOf(BundleRowUi("pkg.rubin", "Disable Rubin", Status.UNKNOWN, UiText.Raw(BundlePlanner.NEEDS_SHIZUKU))),
                undoable = 1, needsAccess = false, message = UiText.Raw("1 of 1 applied and verified."),
            ),
        ),
        contentPadding = PaddingValues(), onApply = {}, onUndo = {}, onRetry = {}, onOpenControl = {}, onOpenList = {}, onOpenSetup = { _ -> },
    )
}
