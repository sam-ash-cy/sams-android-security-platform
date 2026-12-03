package sams.security.app.ui.screens.settings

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
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.app.ui.components.InfoBanner
import androidx.compose.ui.tooling.preview.Preview
import sams.security.app.ui.components.DetailRow
import sams.security.app.ui.components.NavRow
import sams.security.app.ui.components.SectionHeader
import sams.security.app.ui.components.SubHeader
import sams.security.app.ui.components.ToggleRow
import sams.security.app.ui.resolve
import sams.security.app.ui.theme.AppTheme
import sams.security.app.ui.theme.LocalSpacing
import sams.security.core.AppSettings
import sams.security.core.Tier
import sams.security.app.ui.components.ChoiceRows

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
    dataMessage: UiText? = null,
    showProfiles: Boolean = true,
    onExport: () -> Unit = {},
    onImport: () -> Unit = {},
    onSaveReport: () -> Unit = {},
    onLogRetention: (String) -> Unit = {},
    onClearAppLog: () -> Unit = {},
    onClearAuditLog: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
        if (ui.lock.isNotEmpty()) {
            SectionHeader(stringResource(R.string.settings_app_lock_header))
            Switches(ui.lock.take(1), onSwitch)
            ui.lockAfter?.let { current ->
                ChoiceRows(SettingsMapper.LOCK_AFTER.resolved(), current, ui.lockAfterLockedBy, onLockAfter)
            }
            Switches(ui.lock.drop(1), onSwitch)
        }
        if (ui.security.isNotEmpty()) { SectionHeader(stringResource(R.string.settings_security_header)); Switches(ui.security, onSwitch) }
        if (ui.changes.isNotEmpty()) { SectionHeader(stringResource(R.string.settings_changes_header)); Switches(ui.changes, onSwitch) }

        if (ui.background.isNotEmpty()) {
            SectionHeader(stringResource(R.string.settings_background_header))
            Switches(ui.background.take(1), onSwitch)
            ui.checkEvery?.let { current ->
                SubHeader(stringResource(R.string.settings_check_every_header))
                ChoiceRows(SettingsMapper.CHECK_EVERY.resolved(), current, ui.checkEveryLockedBy, onCheckEvery)
            }
            if (ui.background.size > 1) {
                SubHeader(stringResource(R.string.settings_notify_header))
                Switches(ui.background.drop(1), onSwitch)
            }
            if (ui.notificationsBlocked) {
                InfoBanner(
                    stringResource(R.string.settings_notifications_off),
                    Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s),
                    actionLabel = stringResource(R.string.settings_open_notification_settings),
                    onAction = onOpenNotificationSettings,
                )
            }
            ui.battery?.let { NavRow(stringResource(R.string.settings_battery), onOpenBattery, supporting = it.resolve()) }
        }

        SectionHeader(stringResource(R.string.settings_access_header))
        DetailRow(stringResource(R.string.settings_current_access), ui.access.resolve())
        NavRow(stringResource(R.string.settings_check_again), onCheckAccess, supporting = stringResource(R.string.settings_check_again_supporting))
        NavRow(stringResource(R.string.settings_open_setup), onOpenSetup)

        if (ui.theme != null) {
            SectionHeader(stringResource(R.string.settings_appearance_header))
            ChoiceRows(SettingsMapper.THEMES.resolved(), ui.theme, ui.themeLockedBy, onTheme)
        }

        SectionHeader(stringResource(R.string.settings_data_header))
        if (showProfiles) {
            NavRow(stringResource(R.string.settings_export), onExport, supporting = stringResource(R.string.settings_export_supporting))
            NavRow(stringResource(R.string.settings_import), onImport, supporting = stringResource(R.string.settings_import_supporting))
        }
        NavRow(stringResource(R.string.settings_save_report), onSaveReport, supporting = stringResource(R.string.settings_save_report_supporting))
        ui.logRetention?.let { current -> ChoiceRows(SettingsMapper.LOG_RETENTION.resolved(), current, ui.logRetentionLockedBy, onLogRetention) }
        if (ui.showClearLogs) {
            NavRow(stringResource(R.string.settings_clear_app_log), onClearAppLog, supporting = stringResource(R.string.settings_clear_app_log_supporting))
            NavRow(stringResource(R.string.settings_clear_audit_log), onClearAuditLog, supporting = stringResource(R.string.settings_clear_audit_log_supporting))
        }
        dataMessage?.let {
            Text(
                it.resolve(),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        SectionHeader(stringResource(R.string.settings_about_header))
        NavRow(stringResource(R.string.settings_about_app), onOpenAbout)
        NavRow(stringResource(R.string.settings_reset), onReset, supporting = stringResource(R.string.settings_reset_supporting))
        Spacer(Modifier.height(spacing.l))
    }
}

/** On/off rows. A brand-locked row is disabled and says who set it instead of its usual explanation. */
@Composable
private fun Switches(rows: List<SwitchUi>, onSwitch: (String, Boolean) -> Unit) = rows.forEach { r ->
    ToggleRow(
        headline = r.title.resolve(),
        checked = r.on,
        onCheckedChange = { onSwitch(r.key, it) },
        supporting = r.lockedBy?.let { stringResource(R.string.choice_set_by, it) } ?: r.supporting.resolve(),
        enabled = r.enabled && r.lockedBy == null,
        stateLabel = stringResource(if (r.on) R.string.settings_on else R.string.settings_off),
    )
}

/** Choice labels for [ChoiceRows], which takes plain text. */
@Composable
private fun List<Pair<String, UiText>>.resolved(): List<Pair<String, String>> = map { (value, label) -> value to label.resolve() }

@Preview(name = "Settings light")
@Preview(name = "Settings dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsPreview() = AppTheme {
    SettingsScreen(
        SettingsMapper.toUi(
            AppSettings.keys.mapValues { it.value.default }, { it == AppSettings.BLOCK_OVERLAYS }, { false },
            "Device Guard", Tier.NONE, 36,
        ),
        PaddingValues(),
    )
}
