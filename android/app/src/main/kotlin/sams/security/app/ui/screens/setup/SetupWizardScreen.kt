package sams.security.app.ui.screens.setup

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sams.security.app.R
import sams.security.app.di.appContainer
import sams.security.app.ui.components.DetailRow
import sams.security.app.ui.resolve
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.app.ui.theme.AppTheme
import sams.security.app.ui.theme.LocalSpacing
import sams.security.privilege.ShizukuState

/** What the wizard's buttons do. Kept apart from the screen so previews need no container. */
data class WizardActions(
    val onCheckOnly: () -> Unit = {},
    val onFix: () -> Unit = {},
    val onGetShizuku: () -> Unit = {},
    val onOpenDeveloperOptions: () -> Unit = {},
    val onWirelessIsOn: () -> Unit = {},
    val onOpenShizuku: () -> Unit = {},
    val onAllowShizuku: () -> Unit = {},
    val onFinish: () -> Unit = {},
    val onOpenLog: () -> Unit = {},
    val onDone: () -> Unit = {},
)

/**
 * Shizuku-first access setup, one step per page (ADR 0017 Update M4). The page follows live state, so
 * coming back from Shizuku or Settings moves it on by itself; back leaves the wizard at any step.
 */
@Composable
fun SetupWizardRoute(needsShizuku: Boolean, welcome: Boolean, nav: Navigator) {
    val container = appContainer()
    val vm = setupViewModel(container)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val links = rememberSetupLinks(container)
    RefreshOnResume(container)
    var welcomeDone by rememberSaveable { mutableStateOf(!welcome) }
    var saidWirelessIsOn by rememberSaveable { mutableStateOf(false) }
    val step = SetupFlow.step(welcomeDone, state.canWriteSettings, state.shizuku, needsShizuku, state.wirelessDebuggingOn, saidWirelessIsOn)
    // Shizuku's own permission is the only dialog the app can show; ask once per visit when it's waiting.
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(step, state.shizuku) {
        if (step == SetupStep.ALLOW && state.shizuku == ShizukuState.PERMISSION_NEEDED && !asked) {
            asked = true
            links.askShizukuPermission()
        }
    }
    // Any choice on the welcome page counts as Setup having been offered, so it isn't shown again.
    fun chose() = container.prefs.markSetupOffered()
    AppScaffold(title = stringResource(R.string.setup_wizard_title), nav = nav) { padding ->
        SetupWizardScreen(
            step, state, padding, showComputerRoute = !needsShizuku,
            actions = WizardActions(
                onCheckOnly = { chose(); nav.back() },
                onFix = { chose(); welcomeDone = true },
                onGetShizuku = links::getShizuku,
                onOpenDeveloperOptions = links::openDeveloperOptions,
                onWirelessIsOn = { saidWirelessIsOn = true },
                onOpenShizuku = links::openShizuku,
                onAllowShizuku = links::askShizukuPermission,
                onFinish = vm::grant,
                onOpenLog = { nav.open(Route.Log) },
                onDone = nav::back,
            ),
        )
    }
}

@Composable
fun SetupWizardScreen(
    step: SetupStep,
    state: SetupUiState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    showComputerRoute: Boolean = true,
    actions: WizardActions = WizardActions(),
) {
    val spacing = LocalSpacing.current
    Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
        step.number?.let {
            Text(
                stringResource(R.string.setup_wizard_step, it, SetupFlow.STEPS),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = spacing.gutter, end = spacing.gutter, top = spacing.m),
            )
        }
        // The step title is the heading and is announced when the step changes on its own.
        Text(
            stringResource(title(step)),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier
                .padding(horizontal = spacing.gutter, vertical = spacing.s)
                .semantics { heading(); liveRegion = LiveRegionMode.Polite },
        )
        when (step) {
            SetupStep.WELCOME -> Welcome(actions)
            SetupStep.GET_SHIZUKU -> GetShizuku(state, showComputerRoute, actions)
            SetupStep.WIRELESS_DEBUGGING -> WirelessDebugging(actions)
            SetupStep.START_SHIZUKU -> StartShizuku(actions)
            SetupStep.ALLOW -> Allow(state, actions)
            SetupStep.DONE -> Done(state, actions)
        }
        Spacer(Modifier.height(spacing.l))
    }
}

@StringRes
private fun title(step: SetupStep): Int = when (step) {
    SetupStep.WELCOME -> R.string.setup_wizard_welcome
    SetupStep.GET_SHIZUKU -> R.string.setup_wizard_get_shizuku
    SetupStep.WIRELESS_DEBUGGING -> R.string.setup_wizard_wireless_title
    SetupStep.START_SHIZUKU -> R.string.setup_start_shizuku
    SetupStep.ALLOW -> R.string.setup_wizard_allow_title
    SetupStep.DONE -> R.string.setup_wizard_done_title
}

@Composable
private fun Welcome(actions: WizardActions) {
    Step(stringResource(R.string.setup_wizard_welcome_body))
    Step(stringResource(R.string.setup_wizard_welcome_fix))
    ActionButton(stringResource(R.string.setup_wizard_check_only), actions.onCheckOnly)
    ActionButton(stringResource(R.string.setup_wizard_also_fix), actions.onFix, primary = false)
}

@Composable
private fun GetShizuku(state: SetupUiState, showComputerRoute: Boolean, actions: WizardActions) {
    if (state.shizuku == ShizukuState.UNSUPPORTED) {
        Step(stringResource(R.string.setup_wizard_shizuku_too_old))
        ActionButton(stringResource(R.string.setup_wizard_update_shizuku), actions.onGetShizuku)
    } else {
        Step(stringResource(R.string.setup_wizard_shizuku_about))
        Step(stringResource(R.string.setup_wizard_install_then_back))
        ActionButton(stringResource(R.string.setup_wizard_get_shizuku), actions.onGetShizuku)
    }
    if (showComputerRoute) ComputerRoute()
}

@Composable
private fun WirelessDebugging(actions: WizardActions) {
    Step(stringResource(R.string.setup_wizard_wireless_about))
    Step(stringResource(R.string.setup_wizard_wireless_step_1))
    Step(stringResource(R.string.setup_wizard_wireless_step_2))
    Step(stringResource(R.string.setup_wizard_greyed_out))
    ActionButton(stringResource(R.string.setup_wizard_open_settings), actions.onOpenDeveloperOptions)
    ActionButton(stringResource(R.string.setup_wizard_wireless_is_on), actions.onWirelessIsOn, primary = false)
}

@Composable
private fun StartShizuku(actions: WizardActions) {
    Step(stringResource(R.string.setup_wizard_start_step_1))
    Step(stringResource(R.string.setup_wizard_start_step_2))
    Step(stringResource(R.string.setup_wizard_start_after_restart))
    ActionButton(stringResource(R.string.setup_open_shizuku), actions.onOpenShizuku)
}

@Composable
private fun Allow(state: SetupUiState, actions: WizardActions) {
    when (state.shizuku) {
        ShizukuState.PERMISSION_NEEDED -> {
            Step(stringResource(R.string.setup_wizard_choose_allow))
            ActionButton(stringResource(R.string.setup_wizard_ask_again), actions.onAllowShizuku)
        }
        ShizukuState.PERMISSION_DENIED -> {
            Step(stringResource(R.string.setup_wizard_denied))
            ActionButton(stringResource(R.string.setup_open_shizuku), actions.onOpenShizuku)
        }
        else -> {
            Step(stringResource(R.string.setup_wizard_last_step))
            ActionButton(stringResource(if (state.grantFailed) R.string.action_try_again else R.string.setup_finish), actions.onFinish)
            if (state.grantFailed) ActionButton(stringResource(R.string.setup_wizard_see_app_log), actions.onOpenLog, primary = false)
        }
    }
    state.message?.let { Message(it.resolve()) }
}

@Composable
private fun Done(state: SetupUiState, actions: WizardActions) {
    state.message?.let { Message(it.resolve()) }
    HiddenSettingsRow(state)
    DetailRow(
        stringResource(R.string.setup_apps_permissions),
        stringResource(if (state.shizuku == ShizukuState.READY) R.string.setup_wizard_only_while_running else R.string.setup_not_set_up),
    )
    if (state.shizuku == ShizukuState.READY) {
        Step(stringResource(R.string.setup_wizard_after_restart))
        Step(stringResource(R.string.setup_wizard_wireless_off_now))
    }
    ActionButton(stringResource(R.string.action_done), actions.onDone)
}

/** Results arrive while the user waits, so they're announced. */
@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .padding(horizontal = LocalSpacing.current.gutter, vertical = LocalSpacing.current.s)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Preview(name = "Wizard step 2")
@Preview(name = "Wizard step 2 dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WizardPreview() = AppTheme {
    SetupWizardScreen(SetupStep.WIRELESS_DEBUGGING, SetupUiState(shizuku = ShizukuState.NOT_RUNNING), PaddingValues())
}
