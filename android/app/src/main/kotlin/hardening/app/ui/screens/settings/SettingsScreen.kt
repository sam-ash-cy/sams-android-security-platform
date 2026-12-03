package hardening.app.ui.screens.settings

import android.provider.Settings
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import hardening.app.ui.components.InfoBanner
import androidx.compose.ui.tooling.preview.Preview
import hardening.app.ui.components.DetailRow
import hardening.app.ui.components.NavRow
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.components.ToggleRow
import hardening.app.ui.resolve
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.core.AppSettings
import hardening.core.Tier
import hardening.app.ui.components.ChoiceRows

@Composable
fun SettingsScreen(
    ui: SettingsUi,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onSwitch: (String, Boolean) -> Unit = { _, _ -> },
    onLockAfter: (String) -> Unit = {},
    onCheckEvery: (String) -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenBattery: () -> Unit = {},
    onTheme: (String) -> Unit = {},
    onCheckAccess: () -> Unit = {},
    onOpenSetup: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onReset: () -> Unit = {},
    /** Result of the last export, import or report, read out when it changes. */
    dataMessage: String? = null,
    showProfiles: Boolean = true,
    onExport: () -> Unit = {},
    onImport: () -> Unit = {},
    onSaveReport: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
        if (ui.lock.isNotEmpty()) {
            SectionHeader("App lock")
            Switches(ui.lock.take(1), onSwitch)
            ui.lockAfter?.let { current ->
                ChoiceRows(SettingsMapper.LOCK_AFTER, current, ui.lockAfterLockedBy, onLockAfter) { label ->
                    "Lock ${label.replaceFirstChar { it.lowercase() }}"
                }
            }
            Switches(ui.lock.drop(1), onSwitch)
        }
        if (ui.security.isNotEmpty()) { SectionHeader("Security"); Switches(ui.security, onSwitch) }
        if (ui.changes.isNotEmpty()) { SectionHeader("Changes"); Switches(ui.changes, onSwitch) }

        if (ui.background.isNotEmpty()) {
            SectionHeader("Background and notifications")
            Switches(ui.background.take(1), onSwitch)
            ui.checkEvery?.let { current -> ChoiceRows(SettingsMapper.CHECK_EVERY, current, ui.checkEveryLockedBy, onCheckEvery) }
            Switches(ui.background.drop(1), onSwitch)
            if (ui.notificationsBlocked) {
                InfoBanner(
                    "Notifications are off for this app, so nothing will be shown.",
                    Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s),
                    actionLabel = "Open notification settings",
                    onAction = onOpenNotificationSettings,
                )
            }
            ui.battery?.let { NavRow("Battery", onOpenBattery, supporting = it) }
        }

        SectionHeader("Access")
        DetailRow("Current access", ui.access.resolve())
        NavRow("Check again", onCheckAccess, supporting = "After starting Shizuku or running the adb command")
        NavRow("Open Setup", onOpenSetup)

        if (ui.theme != null) {
            SectionHeader("Appearance")
            ChoiceRows(SettingsMapper.THEMES, ui.theme, ui.themeLockedBy, onTheme)
        }

        SectionHeader("Data")
        if (showProfiles) {
            NavRow("Export profile", onExport, supporting = "Saves which settings are hardened, to set up another phone the same way")
            NavRow("Import profile", onImport, supporting = "Previews a saved profile's changes before anything changes")
        }
        NavRow("Save audit report", onSaveReport, supporting = "A Markdown file listing each check and its status, without values")
        dataMessage?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        SectionHeader("About")
        DetailRow("Version", ui.version)
        DetailRow("Telemetry", "None. This app has no internet permission. Nothing it reads leaves the phone.")
        NavRow("About this app", onOpenAbout)
        NavRow("Reset app settings", onReset, supporting = "Doesn't undo changes made to your phone")
        Spacer(Modifier.height(spacing.l))
    }
}

/** On/off rows. A brand-locked row is disabled and says who set it instead of its usual explanation. */
@Composable
private fun Switches(rows: List<SwitchUi>, onSwitch: (String, Boolean) -> Unit) = rows.forEach { r ->
    ToggleRow(
        headline = r.title,
        checked = r.on,
        onCheckedChange = { onSwitch(r.key, it) },
        supporting = r.lockedBy?.let { "Set by $it" } ?: r.supporting,
        enabled = r.enabled && r.lockedBy == null,
        stateLabel = if (r.on) "On" else "Off",
    )
}

@Preview(name = "Settings light")
@Preview(name = "Settings dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsPreview() = AppTheme {
    SettingsScreen(
        SettingsMapper.toUi(
            AppSettings.keys.mapValues { it.value.default }, { it == AppSettings.BLOCK_OVERLAYS }, { false },
            "Device Guard", Tier.NONE, 36, "1.0",
        ),
        PaddingValues(),
    )
}
