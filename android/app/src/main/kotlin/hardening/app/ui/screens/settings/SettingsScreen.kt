package hardening.app.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import hardening.app.work.Notifier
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
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import hardening.app.security.Biometrics
import hardening.app.ui.components.ChangeGateDialog
import hardening.app.ui.components.InfoBanner
import hardening.app.ui.components.Reauth
import hardening.app.ui.components.rememberChangeGate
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
import hardening.store.LogLevel

/** One switch on the page. [lockedBy] names the brand when the user can't change it. */
@Immutable
data class SwitchUi(val key: String, val title: String, val supporting: String, val on: Boolean, val lockedBy: String? = null, val enabled: Boolean = true)

@Immutable
data class SettingsUi(
    /** The lock switch, then "Ask again before changes" while the lock is on. */
    val lock: List<SwitchUi>,
    /** Minutes from [AppSettings.LOCK_AFTER_MINUTES], or null while the lock is off or the row is hidden. */
    val lockAfter: String?,
    val lockAfterLockedBy: String?,
    val security: List<SwitchUi>,
    val changes: List<SwitchUi>,
    /** "Check in the background", then the notification switches while it is on. */
    val background: List<SwitchUi>,
    /** Hours from [AppSettings.CHECK_EVERY_HOURS], or null while the check is off or the row is hidden. */
    val checkEvery: String?,
    val checkEveryLockedBy: String?,
    /** A notification is on (or was just refused) but the phone blocks this app's notifications. */
    val notificationsBlocked: Boolean,
    /** Battery row text while the check is on; null otherwise. */
    val battery: String?,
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
        lockReady: Boolean = true,
        lockMethod: String = "your screen lock",
        notificationsAllowed: Boolean = true,
        notificationsRefused: Boolean = false,
        batteryUnrestricted: Boolean = true,
    ): SettingsUi {
        fun switch(key: String, title: String, supporting: String, enabled: Boolean = true) =
            SwitchUi(key, title, supporting, values[key] == "true", appName.takeIf { locked(key) }, enabled)
                .takeUnless { hidden(key) }
        val lockOn = values[AppSettings.LOCK_APP] == "true"
        val checkOn = values[AppSettings.BACKGROUND_CHECK] == "true" && !hidden(AppSettings.BACKGROUND_CHECK)
        val notifyKeys = listOf(AppSettings.NOTIFY_DRIFT, AppSettings.NOTIFY_SHIZUKU, AppSettings.NOTIFY_OLD_PATCH)
        return SettingsUi(
            lock = listOfNotNull(
                switch(
                    AppSettings.LOCK_APP, "Lock app",
                    when {
                        !lockReady && lockOn -> "Off until the phone has a screen lock again."
                        !lockReady -> "Set a screen lock in the phone's Settings first."
                        else -> "Recommended. Asks for $lockMethod when you open the app."
                    },
                    // Turning it off still works without a screen lock; turning it on needs one.
                    enabled = lockReady || lockOn,
                ),
                if (lockOn) switch(AppSettings.ASK_BEFORE_CHANGES, "Ask again before changes", "Asks again before a bundle, undo or restore, at most once a minute.") else null,
            ),
            lockAfter = values[AppSettings.LOCK_AFTER].takeIf { lockOn && !hidden(AppSettings.LOCK_AFTER) && !hidden(AppSettings.LOCK_APP) },
            lockAfterLockedBy = appName.takeIf { locked(AppSettings.LOCK_AFTER) },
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
                switch(AppSettings.CONFIRM_BEFORE_APPLYING, "Confirm before applying", "Asks before a change or bundle is applied."),
                switch(AppSettings.SHOW_EXPERIMENTAL, "Show experimental controls", "Also lists checks not yet confirmed on real phones. They may not work on yours."),
                switch(AppSettings.AUTO_RESTORE_POINT, "Restore point before a bundle", "Saves a restore point before a bundle changes anything."),
            ),
            background = listOfNotNull(
                switch(AppSettings.BACKGROUND_CHECK, "Check in the background", "Checks the settings this app changed while the battery isn't low. Nothing leaves the phone."),
                // Notifications come only from the background check, so they show only while it is on.
                if (checkOn) switch(AppSettings.NOTIFY_DRIFT, "Notify when a setting is changed back", "Names the settings, never their values.") else null,
                if (checkOn) switch(AppSettings.NOTIFY_SHIZUKU, "Notify when Shizuku stops", "Changes made with Shizuku aren't checked while it's stopped.") else null,
                if (checkOn) switch(AppSettings.NOTIFY_OLD_PATCH, "Notify when the security update is old", "Over ${hardening.core.BackgroundChecks.OLD_PATCH_DAYS} days old.") else null,
            ),
            checkEvery = values[AppSettings.CHECK_EVERY].takeIf { checkOn && !hidden(AppSettings.CHECK_EVERY) },
            checkEveryLockedBy = appName.takeIf { locked(AppSettings.CHECK_EVERY) },
            notificationsBlocked = !notificationsAllowed && (notificationsRefused || (checkOn && notifyKeys.any { values[it] == "true" })),
            battery = if (!checkOn) null
            else if (batteryUnrestricted) "Not limited. Checks run on schedule."
            else "Samsung may put this app to sleep and stop the checks. In the app's Battery page, choose Unrestricted.",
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

    val CHECK_EVERY = listOf("12" to "Every 12 hours", "24" to "Every day", "168" to "Every week")

    val LOCK_AFTER = listOf("0" to "Immediately", "1" to "After 1 minute", "5" to "After 5 minutes", "15" to "After 15 minutes")

    /** True when turning [key] to [on] makes the app's own protection weaker. */
    fun lowers(key: String, on: Boolean): Boolean = AppSettings.keys[key]?.secure?.let { it != on.toString() } == true

    val THEMES = listOf("system" to "Same as the phone", "light" to "Light", "dark" to "Dark")
}

private val NOTIFY_KEYS = setOf(AppSettings.NOTIFY_DRIFT, AppSettings.NOTIFY_SHIZUKU, AppSettings.NOTIFY_OLD_PATCH)

@Composable
fun SettingsRoute(nav: Navigator) {
    val container = appContainer()
    val values by container.settings.values.collectAsStateWithLifecycle()
    val load by container.audit.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current as? FragmentActivity
    val gate = rememberChangeGate()
    // Re-read on resume: the user may have set or removed a screen lock in the phone's Settings.
    var lockReady by remember { mutableStateOf(true) }
    var lockMethod by remember { mutableStateOf("your screen lock") }
    var notificationsAllowed by remember { mutableStateOf(true) }
    var notificationsRefused by remember { mutableStateOf(false) }
    var batteryUnrestricted by remember { mutableStateOf(true) }
    // The switch waiting for Android's notification dialog; it turns on only if the user allows it.
    var waitingKey by remember { mutableStateOf<String?>(null) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = Notifier.allowed(context)
        waitingKey?.let { if (granted) container.settings.set(it, "true") else notificationsRefused = true }
        waitingKey = null
    }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = Notifier.allowed(context)
        if (notificationsAllowed) notificationsRefused = false
        batteryUnrestricted = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        lockReady = Biometrics.availability(context) == Biometrics.Availability.READY
        lockMethod = Biometrics.method(context)
        container.refreshLock()
        onPauseOrDispose { }
    }
    val ui = SettingsMapper.toUi(
        values, container.settings::locked, container.settings::hidden, container.brand.appName,
        (load as? AuditLoad.Ready)?.snapshot?.tier, Build.VERSION.SDK_INT, BuildConfig.VERSION_NAME,
        lockReady, lockMethod, notificationsAllowed, notificationsRefused, batteryUnrestricted,
    )
    fun set(key: String, value: String) {
        container.settings.set(key, value)
        container.refreshLock()
        // Experimental changes which controls are listed, so the audit runs again.
        if (key == AppSettings.SHOW_EXPERIMENTAL) container.audit.refresh()
    }
    ChangeGateDialog(gate)
    var confirmReset by remember { mutableStateOf(false) }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset app settings?") },
            text = { Text("This app's own settings go back to their defaults. Changes made to your phone stay as they are; undo them from the Audit log.") },
            confirmButton = {
                LinkButton("Reset", onClick = {
                    confirmReset = false
                    // Reset can turn the lock and other protections off, so it asks like lowering one does.
                    gate.run(reauth = Reauth.ALWAYS) { container.settings.reset(); container.refreshLock(); container.audit.refresh() }
                })
            },
            dismissButton = { LinkButton("Cancel", onClick = { confirmReset = false }) },
        )
    }
    AppScaffold(title = "Settings", nav = nav) { padding ->
        SettingsScreen(
            ui, padding,
            onSwitch = { key, on ->
                when {
                    // One successful prompt first, so the user knows the lock works before relying on it.
                    key == AppSettings.LOCK_APP && on -> if (activity == null) {
                        container.report(LogLevel.WARNING, "Couldn't turn on app lock", "No screen to show the prompt on")
                    } else {
                        container.authenticate(activity, "Turn on app lock", "Check that the lock works on this phone") { r ->
                            when (r) {
                                Biometrics.Result.Success -> set(key, "true")
                                Biometrics.Result.Cancelled -> Unit
                                is Biometrics.Result.Error -> container.report(LogLevel.WARNING, "Couldn't turn on app lock", r.message)
                            }
                        }
                    }
                    // Android's dialog is asked for only now, when a notification is turned on (ADR 0018).
                    key in NOTIFY_KEYS && on && !notificationsAllowed -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        waitingKey = key
                        container.startTrip() // in case the dialog stops the activity; expires if it doesn't
                        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        notificationsRefused = true // blocked in the phone's settings; the banner links there
                    }
                    SettingsMapper.lowers(key, on) -> gate.run(reauth = Reauth.ALWAYS) { set(key, on.toString()) }
                    else -> set(key, on.toString())
                }
            },
            onLockAfter = { minutes -> gate.run(reauth = Reauth.ALWAYS) { set(AppSettings.LOCK_AFTER, minutes) } },
            onCheckEvery = { set(AppSettings.CHECK_EVERY, it) },
            onOpenNotificationSettings = {
                container.startTrip()
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            },
            onOpenBattery = {
                // Samsung's sleeping-apps lists have no public link; the app's own page has its Battery option.
                container.startTrip()
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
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
    onLockAfter: (String) -> Unit = {},
    onCheckEvery: (String) -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenBattery: () -> Unit = {},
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
        if (ui.lock.isNotEmpty()) {
            SectionHeader("App lock")
            Switches(ui.lock.take(1))
            ui.lockAfter?.let { current ->
                SettingsMapper.LOCK_AFTER.forEach { (value, label) ->
                    ToggleRow(
                        headline = "Lock ${label.replaceFirstChar { it.lowercase() }}",
                        checked = current == value,
                        onCheckedChange = { if (it) onLockAfter(value) },
                        supporting = if (current == value) ui.lockAfterLockedBy?.let { "Set by $it" } else null,
                        enabled = ui.lockAfterLockedBy == null && current != value,
                        stateLabel = if (current == value) "Selected" else "Not selected",
                    )
                }
            }
            Switches(ui.lock.drop(1))
        }
        if (ui.security.isNotEmpty()) { SectionHeader("Security"); Switches(ui.security) }
        if (ui.changes.isNotEmpty()) { SectionHeader("Changes"); Switches(ui.changes) }

        if (ui.background.isNotEmpty()) {
            SectionHeader("Background and notifications")
            Switches(ui.background.take(1))
            ui.checkEvery?.let { current ->
                SettingsMapper.CHECK_EVERY.forEach { (value, label) ->
                    ToggleRow(
                        headline = label,
                        checked = current == value,
                        onCheckedChange = { if (it) onCheckEvery(value) },
                        supporting = if (current == value) ui.checkEveryLockedBy?.let { "Set by $it" } else null,
                        enabled = ui.checkEveryLockedBy == null && current != value,
                        stateLabel = if (current == value) "Selected" else "Not selected",
                    )
                }
            }
            Switches(ui.background.drop(1))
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
