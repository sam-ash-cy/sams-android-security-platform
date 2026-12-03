package sams.security.app.ui.screens.setup

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import sams.security.app.R
import sams.security.app.data.AuditLoad
import sams.security.app.data.AuditRepository
import sams.security.app.di.AppContainer
import sams.security.app.di.appContainer
import sams.security.app.ui.components.CommandBlock
import sams.security.app.ui.components.DetailRow
import sams.security.app.ui.components.LinkButton
import sams.security.app.ui.components.Paragraph
import sams.security.app.ui.components.PrimaryButton
import sams.security.app.ui.components.SecondaryButton
import sams.security.app.ui.components.SectionHeader
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.app.ui.UiText
import sams.security.app.ui.resolve
import sams.security.app.ui.startFirst
import sams.security.app.ui.theme.AppTheme
import sams.security.app.ui.theme.LocalSpacing
import sams.security.privilege.ShizukuState
import sams.security.store.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The catalogue control that reads Wireless debugging; Shizuku's wireless start needs it on. */
private const val WIRELESS_DEBUGGING_CONTROL = "adb.wireless.off"

/** Access as Setup and its wizard see it. */
data class SetupUiState(
    val canWriteSettings: Boolean = false,
    val shizuku: ShizukuState = ShizukuState.NOT_INSTALLED,
    val wirelessDebuggingOn: Boolean = false,
    val message: UiText? = null,
    /** The last Shizuku grant failed: the wizard offers "Try again" and the app log. */
    val grantFailed: Boolean = false,
    val granting: Boolean = false,
)

private data class GrantResult(val message: UiText? = null, val failed: Boolean = false, val running: Boolean = false)

/** Shared by the status page and the wizard, which each get their own copy per back-stack entry. */
class SetupViewModel(
    audit: AuditRepository,
    shizuku: StateFlow<ShizukuState>,
    private val canWriteSettings: () -> Boolean,
    private val grantWithShizuku: () -> String?,
    private val refresh: () -> Unit,
) : ViewModel() {
    private val grant = MutableStateFlow(GrantResult())

    // The audit re-runs on every resume, so a grant made from a computer shows up here too.
    val uiState: StateFlow<SetupUiState> = combine(audit.state, shizuku, grant) { load, sh, g ->
        val wireless = (load as? AuditLoad.Ready)?.snapshot?.finding(WIRELESS_DEBUGGING_CONTROL)?.value == "1"
        SetupUiState(canWriteSettings(), sh, wireless, g.message, g.failed, g.running)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetupUiState())

    /** Uses Shizuku to grant hidden settings access. Ignored while a grant is already running. */
    fun grant() {
        if (grant.value.running) return
        grant.value = GrantResult(running = true)
        viewModelScope.launch {
            val why = withContext(Dispatchers.IO) { grantWithShizuku() }
            grant.value = if (why == null) {
                GrantResult(UiText.res(R.string.setup_grant_done))
            } else {
                GrantResult(UiText.res(R.string.setup_grant_failed, why), failed = true) // why is Shizuku's own text
            }
            refresh()
        }
    }
}

@Composable
internal fun setupViewModel(container: AppContainer = appContainer()): SetupViewModel = viewModel {
    SetupViewModel(container.audit, container.shizuku.state, container::canWriteSettings, container::grantSettingsWithShizuku) {
        container.shizuku.refresh()
        container.audit.refresh()
    }
}

/** Re-reads access whenever the user comes back, e.g. from Shizuku, Settings or a computer. */
@Composable
internal fun RefreshOnResume(container: AppContainer) {
    LifecycleResumeEffect(Unit) {
        container.shizuku.refresh()
        container.audit.refresh()
        onPauseOrDispose { }
    }
}

/** Opens other apps for Setup. Each one leaves the app, so the lock gets its grace first (ADR 0018). */
internal class SetupLinks(private val container: AppContainer, private val context: android.content.Context) {
    fun openShizuku() = open("Couldn't open Shizuku", listOfNotNull(container.shizuku.openAppIntent()))
    fun getShizuku() = open("Couldn't open an app store or browser for Shizuku", container.shizuku.getAppIntents())

    /** No public intent opens Wireless debugging itself, so this opens Developer options, else About phone. */
    fun openDeveloperOptions() = open(
        "Couldn't open Developer options",
        listOf(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_SETTINGS).map(::Intent),
    )

    fun askShizukuPermission() {
        container.lock.beforeLeavingApp() // Shizuku's dialog is another app's screen
        container.shizuku.requestPermission()
    }

    private fun open(failure: String, intents: List<Intent>) {
        container.lock.beforeLeavingApp()
        if (!startFirst(context, *intents.toTypedArray())) container.log.report(LogLevel.WARNING, failure)
    }
}

@Composable
internal fun rememberSetupLinks(container: AppContainer = appContainer()): SetupLinks {
    val context = LocalContext.current
    return remember(container, context) { SetupLinks(container, context) }
}

/** Uses the installed package, since each brand flavour has its own application id. */
fun grantCommand(packageName: String) = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"

/** Access status, reached from the menu after first run (ADR 0017 Update M4). The wizard does the setting up. */
@Composable
fun SetupRoute(nav: Navigator) {
    val container = appContainer()
    val vm = setupViewModel(container)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val links = rememberSetupLinks(container)
    RefreshOnResume(container)
    AppScaffold(title = stringResource(R.string.setup_title), nav = nav) { padding ->
        SetupScreen(
            state, padding,
            onSetUp = { nav.open(Route.SetupWizard(needsShizuku = state.canWriteSettings)) },
            onOpenShizuku = links::openShizuku,
            onAllowShizuku = links::askShizukuPermission,
        )
    }
}

@Composable
fun SetupScreen(
    state: SetupUiState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onSetUp: () -> Unit = {},
    onOpenShizuku: () -> Unit = {},
    onAllowShizuku: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
        Step(stringResource(R.string.setup_intro))
        SectionHeader(stringResource(R.string.setup_access_header))
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            HiddenSettingsRow(state)
            DetailRow(stringResource(R.string.setup_apps_permissions_shizuku), SetupFlow.shizukuStatus(state.shizuku).resolve())
        }
        // One next action per state; starting Shizuku after a restart is one tap, unlike first-time pairing.
        when {
            state.shizuku == ShizukuState.NOT_RUNNING && state.canWriteSettings -> {
                Step(stringResource(R.string.setup_restart_stops_shizuku))
                ActionButton(stringResource(R.string.setup_start_shizuku_again), onOpenShizuku)
            }
            state.shizuku == ShizukuState.PERMISSION_NEEDED -> ActionButton(stringResource(R.string.setup_allow_shizuku), onAllowShizuku)
            state.shizuku == ShizukuState.PERMISSION_DENIED -> {
                Step(stringResource(R.string.setup_denied_status))
                ActionButton(stringResource(R.string.setup_open_shizuku), onOpenShizuku)
            }
            !state.canWriteSettings || state.shizuku != ShizukuState.READY -> ActionButton(stringResource(R.string.setup_set_up_access), onSetUp)
            else -> Unit
        }
        if (!state.canWriteSettings) ComputerRoute()
        Spacer(Modifier.height(spacing.l))
    }
}

/** The no-Shizuku way: a one-time command from a computer. Collapsed, because it's the harder route. */
@Composable
internal fun ComputerRoute() {
    val spacing = LocalSpacing.current
    var open by rememberSaveable { mutableStateOf(false) }
    LinkButton(
        stringResource(if (open) R.string.setup_computer_hide else R.string.setup_computer_show),
        { open = !open },
        Modifier.padding(horizontal = spacing.gutter),
    )
    if (open) {
        Step(stringResource(R.string.setup_computer_step_1))
        Step(stringResource(R.string.setup_computer_step_2))
        Step(stringResource(R.string.setup_computer_step_3))
        CommandBlock(grantCommand(LocalContext.current.packageName))
        Step(stringResource(R.string.setup_computer_refused))
        Step(stringResource(R.string.setup_computer_step_4))
    }
}

/** Shared by the status page and the wizard's last page. */
@Composable
internal fun HiddenSettingsRow(state: SetupUiState) = DetailRow(
    stringResource(R.string.setup_hidden_settings),
    stringResource(if (state.canWriteSettings) R.string.setup_hidden_settings_on else R.string.setup_not_set_up),
)

@Composable
internal fun ActionButton(label: String, onClick: () -> Unit, primary: Boolean = true) {
    val modifier = Modifier.padding(horizontal = LocalSpacing.current.gutter, vertical = LocalSpacing.current.s)
    if (primary) PrimaryButton(label, onClick, modifier) else SecondaryButton(label, onClick, modifier)
}

/** Setup is read step by step, so its paragraphs use the larger body size. */
@Composable
internal fun Step(text: String) = Paragraph(text, style = MaterialTheme.typography.bodyLarge)

@Preview(name = "Setup light")
@Preview(name = "Setup dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SetupPreview() = AppTheme { SetupScreen(SetupUiState(canWriteSettings = true, shizuku = ShizukuState.NOT_RUNNING), PaddingValues()) }
