package sams.security.app.ui.screens.control

import sams.security.app.ui.components.ChangeGateDialog
import sams.security.app.ui.components.ConfirmText
import sams.security.app.ui.components.Reauth
import sams.security.app.ui.components.rememberChangeGate
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import sams.security.core.SettingCommands
import sams.security.core.DenyList
import sams.security.core.ShellCommands
import sams.security.privilege.ShizukuState
import sams.security.store.BundlePlanner
import sams.security.store.ChangeResult
import sams.security.store.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import sams.security.app.di.appContainer
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.core.Evaluator
import sams.security.core.Mechanism
import sams.security.core.Status
import sams.security.core.ValueText
import sams.security.app.ui.ChangeMessages
import sams.security.app.ui.startFirst
import sams.security.app.R
import sams.security.app.ui.UiText
import androidx.compose.ui.res.stringResource

@Composable
fun ControlDetailRoute(controlId: String, nav: Navigator) {
    val container = appContainer()
    val audit = container.audit
    val vm = viewModel { ControlDetailViewModel(audit, controlId) }
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Brand-hidden controls are left out of visibleControls, so a deep link to one shows Missing.
    val control = remember(controlId) { container.visibleControls.firstOrNull { it.id == controlId } }
    // Message, reload counter and the change's coroutine live in the gate's ViewModel, so a rotation keeps them.
    val gate = rememberChangeGate()
    var version by gate::version
    var message by gate::message
    val scope = gate.scope
    var app by rememberSaveable { mutableStateOf("") }
    var choice by rememberSaveable { mutableStateOf<String?>(null) }
    val undoId = control?.let { if (ShellCommands.needsApp(it)) "${it.id}@${app.trim()}" else it.id } ?: controlId
    // Collected, not queried: asking Shizuku here would be binder IPC on the main thread per keystroke.
    val shizukuReady = container.shizuku.state.collectAsStateWithLifecycle().value == ShizukuState.READY
    // An unset key the audit could read: a System one with no default can't be undone, so the switch is off.
    val unset = (state as? ControlDetailUiState.Content)?.control?.let { it.currentRaw == null && it.status != Status.UNKNOWN } ?: false
    val write = remember(control, version, undoId, shizukuReady, unset) {
        control?.let {
            when {
                it.mechanism is Mechanism.Setting -> ControlWriteUi(
                    unwritable = SettingCommands.unwritableReason(it) ?: BundlePlanner.noUndo(it, unset),
                    granted = container.canWriteSettings(),
                    undoable = it.id in container.changes.pending(),
                    grantHint = UiText.res(R.string.control_grant_hint_settings),
                )
                ShellCommands.handles(it) -> ControlWriteUi(
                    unwritable = DenyList.violation(it),
                    granted = shizukuReady,
                    undoable = undoId in container.changes.pending(),
                    grantHint = UiText.res(R.string.control_grant_hint_shizuku),
                    setupNeedsShizuku = true,
                    needsApp = ShellCommands.needsApp(it),
                )
                else -> null
            }
        }
    }
    fun change(action: () -> ChangeResult) {
        scope.launch {
            message = withContext(Dispatchers.IO) { action() }.let { r -> ChangeMessages.changed(r) { v -> control?.let { ValueText.label(it, v) } ?: v } }
            version++
            vm.retry()
        }
    }
    ChangeGateDialog(gate)
    val applyText = ConfirmText(
        stringResource(R.string.control_apply_confirm_title),
        stringResource(R.string.control_apply_confirm_body, control?.title.orEmpty()),
        stringResource(R.string.action_apply),
    )
    AppScaffold(title = (state as? ControlDetailUiState.Content)?.control?.title ?: stringResource(R.string.control_fallback_title), nav = nav) { padding ->
        ControlDetailScreen(
            state, padding,
            onOpenSettings = { container.lock.beforeLeavingApp(); if (!openSystemSettings(context, it)) container.log.report(LogLevel.WARNING, "Couldn't open Settings", it, controlId) },
            onRetry = vm::retry,
            write = write?.copy(message = message),
            // Hardening one setting only confirms; undoing makes the phone less safe, so it can ask again (ADR 0018).
            onApply = {
                control?.let { c ->
                    // A picked value other than the hardened one weakens the phone, so it asks again like undo.
                    val weaker = choice != null && c.hardened?.let { h -> !Evaluator.matches(h, choice!!) } != false
                    gate.run(applyText, if (weaker) Reauth.CHANGES else Reauth.NONE) { change { container.changes.apply(c, app, choice) } }
                }
            },
            onUndo = { gate.run(reauth = Reauth.CHANGES) { change { container.changes.revert(undoId) } } },
            app = app,
            onAppChange = { app = it; message = null },
            choice = choice,
            onChoice = { choice = it; message = null },
            onOpenList = { nav.open(Route.DomainList(it)) },
            onConfirm = { container.confirmationStore.setConfirmed(controlId, it) },
            onOpenSetup = { needsShizuku -> nav.open(Route.SetupWizard(needsShizuku)) },
        )
    }
}

/**
 * Opens only system Settings actions; anything else, or a screen this phone lacks, falls back to the main
 * Settings screen. Returns false when neither could be opened.
 */
private fun openSystemSettings(context: Context, action: String): Boolean {
    val safe = action.takeIf { it.startsWith("android.settings.") || it.startsWith("android.app.action.") } ?: Settings.ACTION_SETTINGS
    return startFirst(context, Intent(safe), Intent(Settings.ACTION_SETTINGS))
}
