package hardening.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hardening.catalogue.Catalogue
import hardening.core.Evaluator
import hardening.core.Finding
import hardening.core.Mechanism
import hardening.core.Tier
import hardening.core.SettingCommands
import hardening.executors.AndroidStateSource
import hardening.executors.SettingsWriter
import hardening.privilege.TierDetector
import hardening.store.ChangeManager
import hardening.store.ChangeResult
import hardening.store.FileSnapshotStore
import hardening.store.Snapshot
import java.io.File

class MainActivity : ComponentActivity() {
    private val catalogue by lazy { loadCatalogue() }
    private var findings by mutableStateOf<List<Finding>>(emptyList())
    private var tier by mutableStateOf(Tier.NONE)
    private var pending by mutableStateOf<Map<String, Snapshot>>(emptyMap())
    private var history by mutableStateOf<List<Snapshot>>(emptyList())
    private var message by mutableStateOf<String?>(null)

    /** Snapshots live in app-internal storage only (ADR 0010); backups are off in the manifest. */
    private val changes by lazy {
        ChangeManager(
            FileSnapshotStore(File(filesDir, "snapshots.json")),
            SettingsWriter(contentResolver),
            Build.FINGERPRINT,
            System::currentTimeMillis,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MonoTheme {
                Surface(Modifier.fillMaxSize()) {
                    var screen by rememberSaveable { mutableStateOf<String?>(null) }
                    var category by rememberSaveable { mutableStateOf<String?>(null) }
                    var controlId by rememberSaveable { mutableStateOf<String?>(null) }
                    BackHandler(enabled = screen != null || category != null || controlId != null) {
                        message = null
                        when {
                            controlId != null -> controlId = null
                            screen != null -> screen = null
                            else -> category = null
                        }
                    }
                    val detail = controlId?.let { id -> findings.firstOrNull { it.control.id == id } }
                    val file = category?.let { c -> catalogue.files.firstOrNull { it.category == c } }
                    when {
                        detail != null -> DetailScreen(
                            detail,
                            WriteState(
                                SettingCommands.unwritableReason(detail.control),
                                granted = tier != Tier.NONE,
                                undoable = detail.control.id in pending,
                                message = message,
                            ),
                            ::openSettings,
                            onApply = { message = changes.apply(detail.control).describe(); refresh() },
                            onUndo = { message = changes.revert(detail.control.id).describe(); refresh() },
                        )
                        screen == "setup" -> SetupScreen(tier, packageName, ::copy) { refresh() }
                        screen == "history" -> HistoryScreen(
                            history, pending.size, { id -> catalogue[id]?.title ?: id },
                            onUndoAll = {
                                val results = changes.revertAll().values
                                val failed = results.count { it !is ChangeResult.Verified }
                                message = "Undid ${results.size - failed} of ${results.size}" +
                                    if (failed > 0) "; $failed could not be undone" else ""
                                refresh()
                            },
                            message = message,
                        )
                        file != null -> CategoryScreen(file.title, findings.filter { it.control.category == file.category }) {
                            message = null; controlId = it
                        }
                        else -> OverviewScreen(
                            tier, catalogue.files, findings, { category = it },
                            onSetup = { message = null; screen = "setup" },
                            onHistory = { message = null; screen = "history" },
                        )
                    }
                }
            }
        }
    }

    /** Re-reads state whenever the user returns, e.g. after changing something in Settings. */
    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        tier = TierDetector(this).current()
        val visible = catalogue.visible("android", Build.VERSION.SDK_INT, Build.MANUFACTURER)
        findings = Evaluator.evaluate(visible, AndroidStateSource(this))
        pending = changes.pending()
        history = changes.history()
    }

    private fun copy(text: String) {
        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("adb command", text))
    }

    /** Opens only system Settings actions from the bundled catalogue; component targets wait for M4 verification. */
    private fun openSettings(m: Mechanism.Intent) {
        val action = m.action?.takeIf { it.startsWith("android.settings.") || it.startsWith("android.app.action.") }
            ?: Settings.ACTION_SETTINGS
        try {
            startActivity(Intent(action))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: SecurityException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    /** Reads the catalogue bundled in the APK assets only (ADR 0010). */
    private fun loadCatalogue(): Catalogue {
        fun read(dir: String) = assets.list(dir).orEmpty().filter { it.endsWith(".json") }.sorted()
            .map { name -> assets.open("$dir/$name").bufferedReader().use { it.readText() } }
        return Catalogue.parse(read("controls"), read("bundles"))
    }
}
