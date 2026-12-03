package sams.security.app.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import sams.security.app.work.Notifier
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import sams.security.app.ui.UiText
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import sams.security.app.security.Biometrics
import sams.security.app.ui.components.ChangeGateDialog
import sams.security.app.ui.components.Reauth
import sams.security.app.ui.components.rememberChangeGate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sams.security.app.data.AuditLoad
import sams.security.app.di.appContainer
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.core.AppSettings
import sams.security.store.LogLevel
import sams.security.app.ui.startFirst
import sams.security.app.ui.components.ConfirmDialog
import sams.security.app.ui.components.ConfirmText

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
    var lockMethod by remember { mutableStateOf<UiText>(UiText.res(R.string.settings_lock_method_default)) }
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
        container.lock.refreshLock()
        onPauseOrDispose { }
    }
    // Read here: the prompt is shown from a click handler, outside composition.
    val lockPromptTitle = stringResource(R.string.settings_lock_prompt_title)
    val lockPromptSubtitle = stringResource(R.string.settings_lock_prompt_subtitle)
    val ui = SettingsMapper.toUi(
        values, container.settings::locked, container.settings::hidden, container.brand.appName,
        (load as? AuditLoad.Ready)?.snapshot?.tier, Build.VERSION.SDK_INT,
        lockReady, lockMethod, notificationsAllowed, notificationsRefused, batteryUnrestricted,
    )
    fun set(key: String, value: String) {
        container.settings.set(key, value)
        container.lock.refreshLock()
        // Experimental and advanced change which controls are listed, so the audit runs again.
        if (key == AppSettings.SHOW_EXPERIMENTAL || key == AppSettings.SHOW_ADVANCED) container.audit.refresh()
    }
    ChangeGateDialog(gate)
    val data = rememberDataActions(container, nav, gate)
    var confirmReset by remember { mutableStateOf(false) }
    if (confirmReset) {
        ConfirmDialog(
            ConfirmText(
                stringResource(R.string.settings_reset_confirm_title),
                stringResource(R.string.settings_reset_confirm_body),
                stringResource(R.string.settings_reset_confirm),
            ),
            onConfirm = {
                confirmReset = false
                // Reset can turn the lock and other protections off, so it asks like lowering one does.
                gate.run(reauth = Reauth.ALWAYS) { container.settings.reset(); container.lock.refreshLock(); container.audit.refresh() }
            },
            onDismiss = { confirmReset = false },
        )
    }
    AppScaffold(title = stringResource(R.string.settings_title), nav = nav) { padding ->
        SettingsScreen(
            ui, padding,
            onSwitch = { key, on ->
                when {
                    // One successful prompt first, so the user knows the lock works before relying on it.
                    key == AppSettings.LOCK_APP && on -> if (activity == null) {
                        container.log.report(LogLevel.WARNING, "Couldn't turn on app lock", "No screen to show the prompt on")
                    } else {
                        container.lock.authenticate(activity, lockPromptTitle, lockPromptSubtitle) { r ->
                            when (r) {
                                Biometrics.Result.Success -> set(key, "true")
                                Biometrics.Result.Cancelled -> Unit
                                is Biometrics.Result.Error -> container.log.report(LogLevel.WARNING, "Couldn't turn on app lock", r.message)
                            }
                        }
                    }
                    // Android's dialog is asked for only now, when a notification is turned on (ADR 0018).
                    key in NOTIFY_KEYS && on && !notificationsAllowed -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        waitingKey = key
                        container.lock.beforeLeavingApp() // in case the dialog stops the activity; expires if it doesn't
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
                container.lock.beforeLeavingApp()
                val opened = startFirst(
                    context,
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    appDetails(context),
                )
                if (!opened) container.log.report(LogLevel.WARNING, "Couldn't open notification settings")
            },
            onOpenBattery = {
                // Samsung's sleeping-apps lists have no public link; the app's own page has its Battery option.
                container.lock.beforeLeavingApp()
                if (!startFirst(context, appDetails(context))) container.log.report(LogLevel.WARNING, "Couldn't open the app's settings page")
            },
            onTheme = { container.settings.set(AppSettings.THEME, it) },
            onCheckAccess = { container.shizuku.refresh(); container.audit.refresh() },
            onOpenSetup = { nav.open(Route.Setup) },
            onOpenAbout = { nav.open(Route.About) },
            onReset = { confirmReset = true },
            dataMessage = data.message,
            showProfiles = !container.settings.hidden(AppSettings.ROW_PROFILES),
            onExport = data.export,
            onImport = data.import,
            onSaveReport = data.saveReport,
            onLogRetention = { set(AppSettings.LOG_RETENTION, it) },
            onClearAppLog = data.clearAppLog,
            onClearAuditLog = data.clearAuditLog,
        )
    }
}

private fun appDetails(context: Context) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
