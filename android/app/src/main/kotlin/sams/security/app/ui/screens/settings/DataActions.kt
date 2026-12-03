package sams.security.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import sams.security.app.BuildConfig
import sams.security.app.data.AuditLoad
import sams.security.app.data.AuditReport
import sams.security.app.data.DeviceInfo
import sams.security.app.data.ReportText
import sams.security.app.di.AppContainer
import sams.security.app.ui.components.ChangeGate
import sams.security.app.ui.components.ConfirmDialog
import sams.security.app.ui.components.ConfirmText
import sams.security.app.ui.components.Reauth
import sams.security.app.ui.components.StatusDefaults
import sams.security.app.ui.UiText
import sams.security.app.ui.resolve
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.core.AppSettings
import sams.security.core.ImportedProfile
import sams.security.core.Profiles
import sams.security.core.Status
import sams.security.core.Tier
import sams.security.store.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Export, import and the audit report, through the system file picker: no storage permission (ADR 0010 Update M6). */
class DataActions internal constructor(
    val message: UiText?,
    val export: () -> Unit,
    val import: () -> Unit,
    val saveReport: () -> Unit,
    val clearAppLog: () -> Unit,
    val clearAuditLog: () -> Unit,
)

internal enum class ClearTarget { APP_LOG, AUDIT_LOG }

/**
 * The open dialog, the parsed profile and the last message. Held in the Settings entry's ViewModel, not in
 * `remember`, so rotating the phone keeps them, and a save or clear that is still running finishes and shows its
 * message on the new screen. Process death drops them; nothing is written until the user confirms, so they pick the file again.
 */
internal class DataActionsState : ViewModel() {
    var message by mutableStateOf<UiText?>(null)
    var clearing by mutableStateOf<ClearTarget?>(null)
    var pending by mutableStateOf<ImportedProfile?>(null)
}

@Composable
fun rememberDataActions(container: AppContainer, nav: Navigator, gate: ChangeGate): DataActions {
    // The application context: work in the ViewModel's scope can outlive this Activity.
    val context = LocalContext.current.applicationContext
    val state = viewModel { DataActionsState() }
    // Work outlives the screen, so a rotation mid-save doesn't cancel it or lose its message.
    val scope = state.viewModelScope
    var message by state::message
    var clearing by state::clearing
    var pending by state::pending

    fun ready() = (container.audit.state.value as? AuditLoad.Ready)?.snapshot

    fun write(uri: Uri?, done: UiText, text: () -> String) {
        uri ?: return
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    // "wt" truncates, so a shorter file doesn't keep the end of an older one.
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text().encodeToByteArray()) }
                }
                done
            } catch (e: Exception) {
                container.log.report(LogLevel.WARNING, "Couldn't save the file", e.message ?: e::class.simpleName.orEmpty())
                UiText.res(R.string.data_save_failed)
            }
        }
    }

    val exportTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val s = ready() ?: run { if (uri != null) message = UiText.res(R.string.data_wait_for_check); return@rememberLauncherForActivityResult }
        write(uri, UiText.res(R.string.data_profile_saved)) {
            Profiles.encode(
                Profiles.export(
                    s.findings.map { it.control },
                    passing = s.findings.filter { it.status == Status.PASS }.map { it.control.id }.toSet(),
                    current = { id -> s.finding(id)?.value },
                    settings = container.settings::get,
                    appVersion = BuildConfig.VERSION_NAME,
                ),
            )
        }
    }
    val reportTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val s = ready() ?: run { if (uri != null) message = UiText.res(R.string.data_wait_for_check); return@rememberLauncherForActivityResult }
        val device = DeviceInfo(Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT, Build.VERSION.SECURITY_PATCH)
        val text = reportText(context)
        write(uri, UiText.res(R.string.data_report_saved)) { AuditReport.markdown(container.brand.appName, s, device, LocalDate.now().toString(), text) }
    }
    val importFrom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    Profiles.import(
                        readCapped(context, uri), container.visibleControls.associateBy { it.id }, container.settings::get,
                        // A row the brand hides is as fixed as a locked one: the user couldn't change it either.
                        locked = { container.settings.locked(it) || container.settings.hidden(it) },
                    )
                } catch (e: Exception) {
                    container.log.report(LogLevel.WARNING, "Couldn't read the file", e.message ?: e::class.simpleName.orEmpty())
                    null
                }
            }
            when (result) {
                null -> message = UiText.res(R.string.data_read_failed)
                // The reason is :shared:core's own text.
                is Profiles.Result.Invalid -> message = UiText.res(R.string.data_import_rejected, result.reason)
                is Profiles.Result.Ok -> { message = null; pending = result.profile }
            }
        }
    }

    pending?.let { p ->
        ConfirmDialog(
            ConfirmText(
                stringResource(R.string.data_import_title),
                (importSummary(p).map { it.resolve() } + importedSettings(p).map { "• " + it.resolve() }).joinToString("\n"),
                stringResource(R.string.data_import_confirm),
            ),
            onConfirm = {
                pending = null
                // A profile can only strengthen settings, so it asks like any other change.
                gate.run(reauth = Reauth.CHANGES) {
                    p.settings.forEach { (k, v) -> container.settings.set(k, v) }
                    container.lock.refreshLock()
                    // Show advanced or experimental may have changed which controls are listed.
                    container.audit.refresh()
                    // A warning, so the App log (which hides info) lists them as the dialog says; capped so a crafted file can't flood it.
                    if (p.rejected.isNotEmpty()) {
                        val shown = p.rejected.take(20).joinToString("; ")
                        container.log.report(LogLevel.WARNING, "Some profile entries were left out", if (p.rejected.size > 20) "$shown; and ${p.rejected.size - 20} more" else shown)
                    }
                    if (p.bundle.controls.isEmpty()) {
                        message = UiText.res(R.string.data_imported_nothing_to_change)
                    } else {
                        // A new id per import: a preview still open from an earlier import can't apply this one's or vice versa.
                        val id = "${Profiles.BUNDLE_ID}-${System.currentTimeMillis()}"
                        container.importedProfile = p.copy(bundle = p.bundle.copy(id = id))
                        nav.open(Route.BundlePreview(id))
                    }
                }
            },
            onDismiss = { pending = null },
        )
    }

    clearing?.let { target ->
        val audit = target == ClearTarget.AUDIT_LOG
        ConfirmDialog(
            ConfirmText(
                stringResource(if (audit) R.string.settings_clear_audit_log_confirm_title else R.string.settings_clear_app_log_confirm_title),
                stringResource(if (audit) R.string.settings_clear_audit_log_confirm_body else R.string.settings_clear_app_log_confirm_body),
                stringResource(R.string.action_clear),
            ),
            onConfirm = {
                clearing = null
                // Deleting the audit trail could hide what someone changed, so it always asks with the lock on.
                gate.run(reauth = if (audit) Reauth.ALWAYS else Reauth.CHANGES) {
                    scope.launch {
                        message = withContext(Dispatchers.IO) {
                            if (!audit) {
                                container.clearAppLog()
                                UiText.res(R.string.settings_app_log_cleared)
                            } else {
                                runCatching { container.clearAuditLog() }.fold(
                                    { UiText.res(R.string.settings_audit_log_cleared) },
                                    { e ->
                                        container.log.report(LogLevel.WARNING, "Couldn't clear the audit log", e.message.orEmpty())
                                        UiText.res(R.string.settings_audit_log_clear_failed)
                                    },
                                )
                            }
                        }
                    }
                }
            },
            onDismiss = { clearing = null },
        )
    }

    fun leave(launch: () -> Unit) {
        container.lock.beforeLeavingApp() // the picker is another app's screen
        launch()
    }
    return DataActions(
        message = message,
        export = { if (ready() == null) message = UiText.res(R.string.data_wait_for_check) else leave { exportTo.launch("security-profile.json") } },
        import = { leave { importFrom.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) } },
        clearAppLog = { clearing = ClearTarget.APP_LOG },
        clearAuditLog = { clearing = ClearTarget.AUDIT_LOG },
        saveReport = { if (ready() == null) message = UiText.res(R.string.data_wait_for_check) else leave { reportTo.launch("audit-report-${LocalDate.now()}.md") } },
    )
}

/** What the import will do, before it does it. Phone changes are previewed next, so they're only counted here. */
internal fun importSummary(p: ImportedProfile): List<UiText> = buildList {
    add(UiText.plural(R.plurals.data_import_phone_settings, p.bundle.controls.size))
    if (p.settings.isNotEmpty()) add(UiText.plural(R.plurals.data_import_app_settings, p.settings.size))
    if (p.rejected.isNotEmpty()) add(UiText.plural(R.plurals.data_import_left_out, p.rejected.size))
}

/** Each app setting the import changes, with its new value, so the user sees what they confirm. */
internal fun importedSettings(p: ImportedProfile): List<UiText> = p.settings.map { (k, v) ->
    val name = when (k) {
        AppSettings.HIDE_IN_RECENTS -> R.string.settings_hide_in_recents
        AppSettings.BLOCK_SCREENSHOTS -> R.string.settings_block_screenshots
        AppSettings.BLOCK_OVERLAYS -> R.string.settings_block_overlays
        AppSettings.SHOW_EXPERIMENTAL -> R.string.settings_show_experimental
        AppSettings.SHOW_ADVANCED -> R.string.settings_show_advanced
        AppSettings.AUTO_RESTORE_POINT -> R.string.settings_auto_restore_point
        AppSettings.ASK_BEFORE_CHANGES -> R.string.settings_ask_before_changes
        AppSettings.CONFIRM_BEFORE_APPLYING -> R.string.settings_confirm_before_applying
        AppSettings.THEME -> R.string.settings_appearance_header
        AppSettings.CHECK_EVERY -> R.string.data_import_check_every
        else -> null
    }
    val value = when (k) {
        AppSettings.THEME -> SettingsMapper.THEMES.firstOrNull { it.first == v }?.second
        AppSettings.CHECK_EVERY -> SettingsMapper.CHECK_EVERY.firstOrNull { it.first == v }?.second
        else -> UiText.res(if (v == "true") R.string.data_import_on else R.string.data_import_off)
    } ?: UiText.Raw(v)
    UiText.res(R.string.data_import_setting_line, name?.let { UiText.res(it) } ?: UiText.Raw(k), value)
}

/** The audit report's words from strings.xml; [AuditReport] itself stays free of Android resources. */
private fun reportText(context: Context) = ReportText(
    title = { context.getString(R.string.report_title, it) },
    date = { context.getString(R.string.report_date, it) },
    phone = { maker, model, android, sdk -> context.getString(R.string.report_phone, maker, model, android, sdk) },
    securityUpdate = { context.getString(R.string.report_security_update, it) },
    access = { tier ->
        val name = when (tier) {
            Tier.NONE, Tier.SETTINGS_UI -> R.string.access_read_only
            Tier.WRITE_SECURE_SETTINGS -> R.string.report_access_hidden_settings
            Tier.SHIZUKU -> R.string.access_shizuku
        }
        context.getString(R.string.report_access, context.getString(name))
    },
    hardened = { pass, scored -> context.resources.getQuantityString(R.plurals.report_hardened, scored, pass, scored) },
    check = context.getString(R.string.report_check),
    status = context.getString(R.string.report_status),
    label = { context.getString(StatusDefaults.label(it)) },
)

/** Reads at most one byte over the limit, so a huge file is refused without loading it all. */
private fun readCapped(context: Context, uri: Uri): String {
    val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readNBytesCompat(Profiles.MAX_BYTES + 1) }
    return bytes.decodeToString()
}

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (out.size() < limit) {
        val n = read(buf, 0, minOf(buf.size, limit - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}
