package hardening.app.ui.screens.setup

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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hardening.app.di.appContainer
import hardening.app.ui.components.DetailRow
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.navigation.Route
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.privilege.ShizukuState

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
    AppScaffold(title = "Set up access", nav = nav) { padding ->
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
                "Step $it of ${SetupFlow.STEPS}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = spacing.gutter, end = spacing.gutter, top = spacing.m),
            )
        }
        // The step title is the heading and is announced when the step changes on its own.
        Text(
            title(step),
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

private fun title(step: SetupStep) = when (step) {
    SetupStep.WELCOME -> "Welcome"
    SetupStep.GET_SHIZUKU -> "Get Shizuku"
    SetupStep.WIRELESS_DEBUGGING -> "Turn on Wireless debugging"
    SetupStep.START_SHIZUKU -> "Start Shizuku"
    SetupStep.ALLOW -> "Allow access"
    SetupStep.DONE -> "You're set"
}

@Composable
private fun Welcome(actions: WizardActions) {
    Step("This app checks how your phone's security settings are set. It never uses the internet.")
    Step("Checking needs no permissions. To fix settings as well, the app needs a one-time setup with a free app called Shizuku.")
    ActionButton("Check my phone", actions.onCheckOnly)
    ActionButton("I also want to fix settings", actions.onFix, primary = false)
}

@Composable
private fun GetShizuku(state: SetupUiState, showComputerRoute: Boolean, actions: WizardActions) {
    if (state.shizuku == ShizukuState.UNSUPPORTED) {
        Step("Your copy of Shizuku is too old for this app. Update it, then come back here.")
        ActionButton("Update Shizuku", actions.onGetShizuku)
    } else {
        Step("Shizuku is a free, open-source app. It lets this app change settings Android keeps hidden, without a computer.")
        Step("Install it, then come back here. This page moves on by itself.")
        ActionButton("Get Shizuku", actions.onGetShizuku)
    }
    if (showComputerRoute) ComputerRoute()
}

@Composable
private fun WirelessDebugging(actions: WizardActions) {
    Step("Shizuku is started through Wireless debugging, a setting for developers. The phone needs to be on Wi-Fi.")
    Step("1. If you don't see Developer options in Settings: open About phone, then Software information, and tap Build number 7 times.")
    Step("2. Open Developer options and turn on Wireless debugging.")
    Step("If a setting is greyed out, Auto Blocker may be on. You can turn it off in Settings, Security and privacy, Auto Blocker.")
    ActionButton("Open Settings", actions.onOpenDeveloperOptions)
    ActionButton("Wireless debugging is on", actions.onWirelessIsOn, primary = false)
}

@Composable
private fun StartShizuku(actions: WizardActions) {
    Step("1. In Shizuku, under Start via Wireless debugging, tap Pairing and follow its steps. You pair only once.")
    Step("2. Tap Start, then come back here.")
    Step("After every restart of the phone, open Shizuku and tap Start again.")
    ActionButton("Open Shizuku", actions.onOpenShizuku)
}

@Composable
private fun Allow(state: SetupUiState, actions: WizardActions) {
    when (state.shizuku) {
        ShizukuState.PERMISSION_NEEDED -> {
            Step("Shizuku asks whether this app may use it. Choose Allow.")
            ActionButton("Ask again", actions.onAllowShizuku)
        }
        ShizukuState.PERMISSION_DENIED -> {
            Step("This app was denied, and Android won't ask again. In Shizuku, open Authorized applications and turn this app on.")
            ActionButton("Open Shizuku", actions.onOpenShizuku)
        }
        else -> {
            Step("Last step: Shizuku gives this app access to hidden settings. That access stays, even after a restart.")
            ActionButton(if (state.grantFailed) "Try again" else "Finish setup", actions.onFinish)
            if (state.grantFailed) ActionButton("See app log", actions.onOpenLog, primary = false)
        }
    }
    state.message?.let { Message(it) }
}

@Composable
private fun Done(state: SetupUiState, actions: WizardActions) {
    state.message?.let { Message(it) }
    DetailRow("Hidden settings", if (state.canWriteSettings) "On, even after a restart" else "Not set up")
    DetailRow(
        "Apps and permissions",
        if (state.shizuku == ShizukuState.READY) "Only while Shizuku is running" else "Not set up",
    )
    if (state.shizuku == ShizukuState.READY) {
        Step("After a restart, open Shizuku and tap Start.")
        Step("You can turn Wireless debugging off now. Shizuku stops until you start it again, and your changes stay.")
    }
    ActionButton("Done", actions.onDone)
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
