package hardening.app.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hardening.app.BuildConfig
import hardening.app.data.AuditLoad
import hardening.app.di.appContainer
import hardening.app.ui.components.DetailRow
import hardening.app.ui.components.LinkButton
import hardening.app.ui.components.NavRow
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.components.ToggleRow
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.navigation.Route
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.core.AppSettings
import hardening.core.Tier

/** One switch on the page. [lockedBy] names the brand when the user can't change it. */
@Immutable
data class SwitchUi(val key: String, val title: String, val supporting: String, val on: Boolean, val lockedBy: String? = null, val enabled: Boolean = true)

@Immutable
data class SettingsUi(
    val security: List<SwitchUi>,
    val changes: List<SwitchUi>,
    val theme: String?,
    val themeLockedBy: String?,
    val access: String,
    val version: String,
)

object SettingsMapper {
    /** Builds the page from effective [values]; rows the brand hides are left out (ADR 0018). */
    fun toUi(
        values: Map<String, String>,
        locked: (String) -> Boolean,
        hidden: (String) -> Boolean,
        appName: String,
        tier: Tier?,
        sdk: Int,
        version: String,
    ): SettingsUi {
        fun switch(key: String, title: String, supporting: String, enabled: Boolean = true) =
            SwitchUi(key, title, supporting, values[key] == "true", appName.takeIf { locked(key) }, enabled)
                .takeUnless { hidden(key) }
        return SettingsUi(
            security = listOfNotNull(
                switch(AppSettings.HIDE_IN_RECENTS, "Hide in Recents", "Recent apps shows a blank card instead of this app's screen."),
                switch(AppSettings.BLOCK_SCREENSHOTS, "Block screenshots", "Stops screenshots and screen recording of this app."),
                switch(
                    AppSettings.BLOCK_OVERLAYS, "Block other apps' overlays",
                    if (sdk >= Build.VERSION_CODES.S) "Hides other apps' floating windows while this app is open, so they can't cover a button."
                    else "Needs Android 12 or later.",
                    enabled = sdk >= Build.VERSION_CODES.S,
                ),
            ),
            changes = listOfNotNull(
                switch(AppSettings.SHOW_EXPERIMENTAL, "Show experimental controls", "Also lists checks not yet confirmed on real phones. They may not work on yours."),
                switch(AppSettings.AUTO_RESTORE_POINT, "Restore point before a bundle", "Saves a restore point before a bundle changes anything."),
            ),
            theme = values[AppSettings.THEME].takeUnless { hidden(AppSettings.THEME) },
            themeLockedBy = appName.takeIf { locked(AppSettings.THEME) },
            access = when (tier) {
                null -> "Checking…"
                Tier.NONE, Tier.SETTINGS_UI -> "Read-only"
                Tier.WRITE_SECURE_SETTINGS -> "Secure settings"
                Tier.SHIZUKU -> "Shizuku"
            },
            version = version,
        )
    }

    val THEMES = listOf("system" to "Same as the phone", "light" to "Light", "dark" to "Dark")
}

@Composable
fun SettingsRoute(nav: Navigator) {
    val container = appContainer()
    val values by container.settings.values.collectAsStateWithLifecycle()
    val load by container.audit.state.collectAsStateWithLifecycle()
    val ui = SettingsMapper.toUi(
        values, container.settings::locked, container.settings::hidden, container.brand.appName,
        (load as? AuditLoad.Ready)?.snapshot?.tier, Build.VERSION.SDK_INT, BuildConfig.VERSION_NAME,
    )
    var confirmReset by remember { mutableStateOf(false) }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset app settings?") },
            text = { Text("This app's own settings go back to their defaults. Changes made to your phone stay as they are; undo them from the Audit log.") },
            confirmButton = { LinkButton("Reset", onClick = { confirmReset = false; container.settings.reset(); container.audit.refresh() }) },
            dismissButton = { LinkButton("Cancel", onClick = { confirmReset = false }) },
        )
    }
    AppScaffold(title = "Settings", nav = nav) { padding ->
        SettingsScreen(
            ui, padding,
            onSwitch = { key, on ->
                container.settings.set(key, on.toString())
                // Experimental changes which controls are listed, so the audit runs again.
                if (key == AppSettings.SHOW_EXPERIMENTAL) container.audit.refresh()
            },
            onTheme = { container.settings.set(AppSettings.THEME, it) },
            onCheckAccess = { container.shizuku.refresh(); container.audit.refresh() },
            onOpenSetup = { nav.open(Route.Setup) },
            onOpenAbout = { nav.open(Route.About) },
            onReset = { confirmReset = true },
        )
    }
}

@Composable
fun SettingsScreen(
    ui: SettingsUi,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onSwitch: (String, Boolean) -> Unit = { _, _ -> },
    onTheme: (String) -> Unit = {},
    onCheckAccess: () -> Unit = {},
    onOpenSetup: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onReset: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
        @Composable
        fun Switches(rows: List<SwitchUi>) = rows.forEach { r ->
            ToggleRow(
                headline = r.title,
                checked = r.on,
                onCheckedChange = { onSwitch(r.key, it) },
                supporting = r.lockedBy?.let { "Set by $it" } ?: r.supporting,
                enabled = r.enabled && r.lockedBy == null,
                stateLabel = if (r.on) "On" else "Off",
            )
        }
        if (ui.security.isNotEmpty()) { SectionHeader("Security"); Switches(ui.security) }
        if (ui.changes.isNotEmpty()) { SectionHeader("Changes"); Switches(ui.changes) }

        SectionHeader("Access")
        DetailRow("Current access", ui.access)
        NavRow("Check again", onCheckAccess, supporting = "After starting Shizuku or running the adb command")
        NavRow("Open Setup", onOpenSetup)

        if (ui.theme != null) {
            SectionHeader("Appearance")
            SettingsMapper.THEMES.forEach { (value, label) ->
                ToggleRow(
                    headline = label,
                    checked = ui.theme == value,
                    onCheckedChange = { if (it) onTheme(value) },
                    supporting = if (ui.theme == value) ui.themeLockedBy?.let { "Set by $it" } else null,
                    enabled = ui.themeLockedBy == null && ui.theme != value,
                    stateLabel = if (ui.theme == value) "Selected" else "Not selected",
                )
            }
        }

        SectionHeader("About")
        DetailRow("Version", ui.version)
        DetailRow("Telemetry", "None. This app has no internet permission. Nothing it reads leaves the phone.")
        NavRow("About this app", onOpenAbout)
        NavRow("Reset app settings", onReset, supporting = "Doesn't undo changes made to your phone")
        Spacer(Modifier.height(spacing.l))
    }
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
