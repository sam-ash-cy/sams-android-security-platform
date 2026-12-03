package hardening.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import hardening.app.R
import hardening.app.BuildConfig
import hardening.app.data.AuditLoad
import hardening.app.data.AuditReport
import hardening.app.data.DeviceInfo
import hardening.app.data.ReportText
import hardening.app.di.AppContainer
import hardening.app.ui.components.ChangeGate
import hardening.app.ui.components.ConfirmDialog
import hardening.app.ui.components.ConfirmText
import hardening.app.ui.components.Reauth
import hardening.app.ui.components.StatusDefaults
import hardening.app.ui.UiText
import hardening.app.ui.resolve
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.navigation.Route
import hardening.core.ImportedProfile
import hardening.core.Profiles
import hardening.core.Status
import hardening.core.Tier
import hardening.store.LogLevel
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
)

@Composable
fun rememberDataActions(container: AppContainer, nav: Navigator, gate: ChangeGate): DataActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<UiText?>(null) }
    var pending by remember { mutableStateOf<ImportedProfile?>(null) }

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
        val s = ready() ?: return@rememberLauncherForActivityResult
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
        val s = ready() ?: return@rememberLauncherForActivityResult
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
                importSummary(p).map { it.resolve() }.joinToString(" "),
                stringResource(R.string.data_import_confirm),
            ),
            onConfirm = {
                pending = null
                // A profile can only strengthen settings, so it asks like any other change.
                gate.run(reauth = Reauth.CHANGES) {
                    p.settings.forEach { (k, v) -> container.settings.set(k, v) }
                    container.lock.refreshLock()
                    if (p.rejected.isNotEmpty()) container.log.report(LogLevel.INFO, "Some profile entries were left out", p.rejected.joinToString("; "))
                    if (p.bundle.controls.isEmpty()) {
                        message = UiText.res(R.string.data_imported_nothing_to_change)
                    } else {
                        container.importedProfile = p
                        container.audit.refresh()
                        nav.open(Route.BundlePreview(Profiles.BUNDLE_ID))
                    }
                }
            },
            onDismiss = { pending = null },
        )
    }

    fun leave(launch: () -> Unit) {
        container.lock.beforeLeavingApp() // the picker is another app's screen
        launch()
    }
    return DataActions(
        message = message,
        export = { if (ready() == null) message = UiText.res(R.string.data_wait_for_check) else leave { exportTo.launch("hardening-profile.json") } },
        import = { leave { importFrom.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) } },
        saveReport = { if (ready() == null) message = UiText.res(R.string.data_wait_for_check) else leave { reportTo.launch("audit-report-${LocalDate.now()}.md") } },
    )
}

/** What the import will do, before it does it. Phone changes are previewed next, so they're only counted here. */
internal fun importSummary(p: ImportedProfile): List<UiText> = buildList {
    add(UiText.plural(R.plurals.data_import_phone_settings, p.bundle.controls.size))
    if (p.settings.isNotEmpty()) add(UiText.plural(R.plurals.data_import_app_settings, p.settings.size))
    if (p.rejected.isNotEmpty()) add(UiText.plural(R.plurals.data_import_left_out, p.rejected.size))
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
