package hardening.app.ui.screens.setup

import hardening.app.ui.components.PrimaryButton
import hardening.app.ui.components.SecondaryButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import hardening.app.data.AuditLoad
import hardening.app.data.AuditRepository
import hardening.app.di.appContainer
import hardening.app.ui.components.CommandBlock
import hardening.app.ui.components.DetailRow
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.core.Tier
import hardening.privilege.ShizukuState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Current access, or null while the first read is still running. */
data class SetupUiState(
    val tier: Tier?,
    val shizuku: ShizukuState = ShizukuState.NOT_INSTALLED,
    val canWriteSettings: Boolean = false,
    val message: String? = null,
    /** False until the user makes a choice on first run; shows the read-only way out. */
    val setupOffered: Boolean = true,
)

class SetupViewModel(
    audit: AuditRepository,
    shizuku: StateFlow<ShizukuState>,
    private val canWriteSettings: () -> Boolean,
    private val setupOffered: () -> Boolean,
    private val markSetupOffered: () -> Unit,
) : ViewModel() {
    private val message = MutableStateFlow<String?>(null)
    private val offered = MutableStateFlow(setupOffered())

    val uiState: StateFlow<SetupUiState> = combine(audit.state, shizuku, message, offered) { load, sh, msg, off ->
        SetupUiState((load as? AuditLoad.Ready)?.snapshot?.tier, sh, canWriteSettings(), msg, off)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetupUiState(null))

    fun show(text: String) { message.value = text }

    /** Any choice on Setup counts: the read-only exit, allowing Shizuku, or a grant. */
    fun chose() {
        if (offered.value) return
        markSetupOffered()
        offered.value = true
    }
}

/** Uses the installed package, since each brand flavour has its own application id. */
fun grantCommand(packageName: String) = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"

@Composable
fun SetupRoute(nav: Navigator) {
    val container = appContainer()
    val vm = viewModel {
        SetupViewModel(
            container.audit, container.shizuku.state, container::canWriteSettings,
            { container.setupOffered }, container::markSetupOffered,
        )
    }
    val state by vm.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        // The user may have started Shizuku or run the adb grant while away from the app.
        container.shizuku.refresh()
        container.audit.refresh()
        onPauseOrDispose { }
    }
    // Shizuku's own permission is the only dialog the app can show; ask once per visit when it's waiting.
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.shizuku) {
        if (state.shizuku == ShizukuState.PERMISSION_NEEDED && !asked) {
            asked = true
            container.startTrip() // Shizuku's dialog is another app's screen
            container.shizuku.requestPermission()
        }
    }
    AppScaffold(title = "Setup", nav = nav) { padding ->
        SetupScreen(
            state, padding,
            onCheckOnly = {
                vm.chose()
                nav.back()
            },
            onAllowShizuku = {
                vm.chose()
                container.startTrip()
                container.shizuku.requestPermission()
            },
            onGrantWithShizuku = {
                vm.chose()
                scope.launch {
                    val why = withContext(Dispatchers.IO) { container.grantSettingsWithShizuku() }
                    vm.show(
                        if (why == null) "Secure settings access granted."
                        else "Shizuku couldn't grant secure settings access: $why. The app log has the details.",
                    )
                    container.audit.refresh()
                }
            },
        )
    }
}

@Composable
fun SetupScreen(
    state: SetupUiState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onCheckOnly: () -> Unit = {},
    onAllowShizuku: () -> Unit = {},
    onGrantWithShizuku: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
        Step(
            "The app can check your settings without any permissions. To change them it needs one of the two " +
                "below. Android doesn't offer these as a normal permission pop-up, so they're set up once here. " +
                "The app never asks for internet, location, contacts, camera or other personal data.",
        )
        if (!state.setupOffered) {
            SecondaryButton(
                "Check my phone only",
                onCheckOnly,
                Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s),
            )
        }
        DetailRow(
            "Current access",
            when (state.tier) {
                null -> "Checking…"
                // SETTINGS_UI is a control tier, never a detected one (TierDetector), so it reads as read-only.
                Tier.NONE, Tier.SETTINGS_UI -> "Read-only"
                Tier.WRITE_SECURE_SETTINGS -> "Secure settings"
                Tier.SHIZUKU -> if (state.canWriteSettings) "Shizuku and secure settings" else "Shizuku"
            },
        )
        SectionHeader("Secure settings access")
        Step("1. On the phone, turn on Developer options and USB debugging.")
        Step("2. Connect the phone to a computer with Android platform tools installed.")
        Step("3. Run this command once. It stays granted until the app is uninstalled.")
        CommandBlock(grantCommand(LocalContext.current.packageName))
        Step("4. Turn USB debugging off again when you are done.")
        Step("If Shizuku is ready, you can skip the computer and use the button in the Shizuku section instead.")

        SectionHeader("Shizuku")
        Step("Shizuku lets the app change app permissions, turn off preinstalled apps and limit background data. It runs with the same rights as a computer connected over adb.")
        DetailRow(
            "Shizuku status",
            when (state.shizuku) {
                ShizukuState.NOT_INSTALLED -> "Not installed"
                ShizukuState.NOT_RUNNING -> "Installed, not running"
                ShizukuState.UNSUPPORTED -> "Too old, update Shizuku"
                ShizukuState.PERMISSION_NEEDED -> "Running, but this app isn't allowed yet"
                ShizukuState.PERMISSION_DENIED -> "Running, but this app was denied"
                ShizukuState.READY -> "Ready"
            },
        )
        Step("1. Install Shizuku from Google Play or its GitHub releases.")
        Step("2. In Developer options, turn on Wireless debugging. Auto Blocker can block USB debugging, so wireless is the reliable way.")
        Step("3. Open Shizuku and choose Start via Wireless debugging. Pair it with the code Android shows.")
        Step("4. Come back here and allow this app.")
        when (state.shizuku) {
            ShizukuState.PERMISSION_NEEDED -> ActionButton("Allow Shizuku access", onAllowShizuku)
            ShizukuState.PERMISSION_DENIED -> Step("Android won't ask again. Open Shizuku, go to Authorized applications and allow this app.")
            ShizukuState.READY -> if (!state.canWriteSettings) ActionButton("Grant secure settings access with Shizuku", onGrantWithShizuku)
            else -> Unit
        }
        state.message?.let { Step(it) }
        Step("5. Turn Wireless debugging off when you are done. Shizuku stops and your changes stay. The app never turns debugging off for you. Start Shizuku again when you need it.")
        Spacer(Modifier.height(spacing.l))
    }
}

@Composable
private fun ActionButton(label: String, onClick: () -> Unit) {
    val spacing = LocalSpacing.current
    PrimaryButton(label, onClick, Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s))
}

@Composable
private fun Step(text: String) {
    val spacing = LocalSpacing.current
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s))
}

@Preview(name = "Setup light")
@Preview(name = "Setup dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SetupPreview() = AppTheme { SetupScreen(SetupUiState(Tier.NONE, ShizukuState.PERMISSION_NEEDED), PaddingValues()) }
