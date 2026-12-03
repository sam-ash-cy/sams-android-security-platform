package hardening.app.ui.screens.bundle

import hardening.app.ui.components.ChangeGateDialog
import hardening.app.ui.components.ConfirmText
import hardening.app.ui.components.Reauth
import hardening.app.ui.components.rememberChangeGate
import hardening.app.ui.components.PrimaryButton
import hardening.app.ui.components.SecondaryButton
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
import hardening.app.di.appContainer
import hardening.app.ui.components.EmptyState
import hardening.app.ui.components.ErrorState
import hardening.app.ui.components.InfoBanner
import hardening.app.ui.components.LoadingState
import hardening.app.ui.components.RowDivider
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.components.StatusRow
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.navigation.Route
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.core.Bundle
import hardening.core.Status
import hardening.store.BundlePlanner
import hardening.core.AppSettings
import hardening.core.Profiles
import hardening.store.LogLevel

@Composable
fun BundlePreviewRoute(bundleId: String, nav: Navigator) {
    val container = appContainer()
    val vm = viewModel(key = "bundle-$bundleId") {
        // An imported profile previews like a bundle, with the options the file picked.
        val imported = container.importedProfile?.takeIf { bundleId == Profiles.BUNDLE_ID }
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
        if (count == 1) "Apply 1 change?" else "Apply $count changes?",
        (if (container.settings.isOn(AppSettings.AUTO_RESTORE_POINT)) "A restore point is saved first. " else "") +
            "You can undo the changes here or from the Audit log.",
        "Apply",
    )
    AppScaffold(title = (state as? BundlePreviewUiState.Content)?.bundle?.title ?: "Bundle", nav = nav) { padding ->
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
        BundlePreviewUiState.Missing -> EmptyState("Bundle not found", "This bundle isn't in the catalogue.", modifier.padding(contentPadding))
        is BundlePreviewUiState.Content -> {
            val b = state.bundle
            LazyColumn(modifier, contentPadding = contentPadding) {
                item(key = "head") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s)) {
                        Text(b.summary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${b.toApply.size} to change, ${b.done.size} already hardened, ${b.skipped.size} left for you",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = spacing.s),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), modifier = Modifier.padding(top = spacing.m)) {
                            PrimaryButton(
                                if (b.toApply.isEmpty()) "Nothing to change" else if (b.toApply.size == 1) "Apply 1 change" else "Apply ${b.toApply.size} changes",
                                onApply,
                                enabled = b.toApply.isNotEmpty() && !b.busy,
                            )
                            if (b.undoable > 0) SecondaryButton("Undo ${b.undoable}", onUndo, enabled = !b.busy)
                        }
                        b.message?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(top = spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
                if (b.needsShizuku) {
                    item(key = "shizuku") {
                        InfoBanner("Start Shizuku and allow this app to include the package, app-op and sensor changes.", actionLabel = "Set up Shizuku", onAction = { onOpenSetup(true) })
                    }
                }
                if (b.needsAccess) {
                    item(key = "access") {
                        InfoBanner("The app needs access to hidden settings before it can change anything.", actionLabel = "Set up access", onAction = { onOpenSetup(false) })
                    }
                }
                section("apply", "Will change", b.toApply, onOpenControl, onOpenList)
                section("skip", "Left for you", b.skipped, onOpenControl, onOpenList)
                section("done", "Already hardened", b.done, onOpenControl, onOpenList)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    key: String,
    title: String,
    rows: List<BundleRowUi>,
    onOpenControl: (String) -> Unit,
    onOpenList: (String) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "$key-header") { SectionHeader(title) }
    items(rows, key = { "$key-${it.id}" }) { r ->
        StatusRow(
            headline = r.title,
            status = r.status,
            supporting = r.note,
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
                skipped = listOf(BundleRowUi("pkg.rubin", "Disable Rubin", Status.UNKNOWN, BundlePlanner.NEEDS_SHIZUKU)),
                undoable = 1, needsAccess = false, message = "1 of 1 applied and verified.",
            ),
        ),
        contentPadding = PaddingValues(), onApply = {}, onUndo = {}, onRetry = {}, onOpenControl = {}, onOpenList = {}, onOpenSetup = { _ -> },
    )
}
