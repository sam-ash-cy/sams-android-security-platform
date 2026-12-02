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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.ViewModel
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Current access, or null while the first read is still running. */
data class SetupUiState(val tier: Tier?)

class SetupViewModel(audit: AuditRepository) : ViewModel() {
    val uiState: StateFlow<SetupUiState> = audit.state
        .map { SetupUiState((it as? AuditLoad.Ready)?.snapshot?.tier) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetupUiState(null))
}

const val GRANT_COMMAND = "adb shell pm grant org.hardening.app android.permission.WRITE_SECURE_SETTINGS"

@Composable
fun SetupRoute(nav: Navigator) {
    val audit = appContainer().audit
    val vm = viewModel { SetupViewModel(audit) }
    val state by vm.uiState.collectAsStateWithLifecycle()
    AppScaffold(title = "Setup", nav = nav) { padding -> SetupScreen(state, padding) }
}

@Composable
fun SetupScreen(state: SetupUiState, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
        DetailRow(
            "Current access",
            when (state.tier) {
                null -> "Checking…"
                Tier.NONE -> "Read-only"
                Tier.WRITE_SECURE_SETTINGS -> "Secure settings"
                Tier.SHIZUKU -> "Shizuku"
                Tier.SETTINGS_UI -> "System Settings only"
            },
        )
        SectionHeader("Secure settings access")
        Step("1. On the phone, turn on Developer options and USB debugging.")
        Step("2. Connect the phone to a computer with Android platform tools installed.")
        Step("3. Run this command once. It stays granted until the app is uninstalled.")
        CommandBlock(GRANT_COMMAND)
        Step("4. Turn USB debugging off again when you are done.")
        SectionHeader("Shizuku")
        Step("Shizuku lets the app change settings that need more than secure settings access. Install Shizuku, start it with wireless debugging, then allow this app when asked.")
        Spacer(Modifier.height(spacing.l))
    }
}

@Composable
private fun Step(text: String) {
    val spacing = LocalSpacing.current
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s))
}

@Preview(name = "Setup light")
@Preview(name = "Setup dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SetupPreview() = AppTheme { SetupScreen(SetupUiState(Tier.NONE), PaddingValues()) }
