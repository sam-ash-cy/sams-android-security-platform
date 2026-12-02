package hardening.app.di

import android.content.Context
import android.os.Build
import hardening.app.BuildConfig
import hardening.core.Brand
import hardening.core.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import hardening.app.HardeningApplication
import hardening.app.data.AuditRepository
import hardening.catalogue.Catalogue
import hardening.core.Control
import hardening.executors.AndroidStateSource
import hardening.core.Tier
import hardening.executors.SettingsWriter
import hardening.privilege.ShizukuAccess
import hardening.privilege.TierDetector
import hardening.core.Mechanism
import hardening.core.ShellAllowlist
import hardening.executors.ShellExecutor
import hardening.store.ShellChangeManager
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import hardening.store.BundleRunner
import hardening.store.ChangeManager
import hardening.store.FileSnapshotStore
import hardening.store.EventLog
import hardening.store.FileEventLog
import hardening.store.LogEntry
import hardening.store.LogLevel
import hardening.app.data.AuditLoad
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The container, for Route composables. Stateless Screens never call this. */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as HardeningApplication).container

/** Hand-built dependencies, created once in [hardening.app.HardeningApplication]. No DI framework. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Shizuku status for Setup and the tier header (ADR 0006). */
    val shizuku = ShizukuAccess(appContext)
    private val tiers = TierDetector(appContext, shizuku)
    private val shell = ShellExecutor(shizuku::newProcess)

    /** Read from the APK's assets only (ADR 0010). Parsing validates it and the deny list. */
    val catalogue: Catalogue by lazy {
        val assets = appContext.assets
        fun read(dir: String) = assets.list(dir).orEmpty().filter { it.endsWith(".json") }.sorted()
            .map { name -> assets.open("$dir/$name").bufferedReader().use { it.readText() } }
        Catalogue.parse(read("controls"), read("bundles"), read("lists"))
    }

    /** The brand this flavor was built for (ADR 0008); its file ships in the APK's assets like the catalogue. */
    val brand: Brand by lazy {
        val text = appContext.assets.open("brands/${BuildConfig.BRAND_ID}.json").bufferedReader().use { it.readText() }
        Catalogue.json.decodeFromString(Brand.serializer(), text)
    }

    /** Bundles narrowed to the controls this brand shows; a bundle left empty is dropped (ADR 0008). */
    val brandBundles: List<Bundle> by lazy {
        catalogue.bundles.map { b ->
            b.copy(controls = b.controls.filter { id ->
                id !in brand.hiddenControls && catalogue[id]?.category !in brand.hiddenCategories
            })
        }.filter { it.controls.isNotEmpty() }
    }

    /** Controls that apply to this device's OS version and maker, minus any the brand hides. */
    val visibleControls: List<Control> by lazy {
        catalogue.visible("android", Build.VERSION.SDK_INT, Build.MANUFACTURER, brand = brand)
    }

    val audit = AuditRepository(
        files = { catalogue.files },
        visibleControls = { visibleControls },
        stateSource = AndroidStateSource(appContext),
        tier = { tiers.current() },
        scope = appScope,
        dispatcher = Dispatchers.Default,
    )

    /** Snapshot, write, read back, undo (ADR 0007). Snapshots stay in app-internal storage (ADR 0010). */
    val changes: ChangeManager by lazy {
        val store = FileSnapshotStore(File(appContext.filesDir, "snapshots.json"))
        ChangeManager(
            store,
            SettingsWriter(appContext.contentResolver),
            Build.FINGERPRINT,
            shell = ShellChangeManager(store, shell, Build.FINGERPRINT, System::currentTimeMillis),
            log = events,
            clock = System::currentTimeMillis,
        )
    }

    /** What the app did and what went wrong, newest last. App-internal storage only (ADR 0010). */
    val events: EventLog by lazy { FileEventLog(File(appContext.filesDir, "events.json")) }

    private val prefs by lazy { appContext.getSharedPreferences("app", Context.MODE_PRIVATE) }
    private val problemsFlow = MutableStateFlow(0)

    /** Warnings and errors logged since the user last opened the log; drives the banner. */
    val unseenProblems: StateFlow<Int> = problemsFlow.asStateFlow()

    private fun countUnseen() {
        val seen = prefs.getLong(LOG_SEEN_AT, 0L)
        problemsFlow.value = events.entries().count { it.level != LogLevel.INFO && it.atEpochMs > seen }
    }

    /**
     * Writes a warning or error to the app log (ADR 0007) and updates the banner. For failures outside
     * [changes], which logs its own. The same problem twice in a row is written once.
     */
    fun report(level: LogLevel, title: String, detail: String = "", controlId: String? = null) {
        appScope.launch(Dispatchers.IO) {
            val last = events.entries().lastOrNull()
            if (last == null || last.title != title || last.detail != detail || last.controlId != controlId) {
                runCatching { events.add(LogEntry(System.currentTimeMillis(), level, title, detail, controlId)) }
            }
            countUnseen()
        }
    }

    fun markLogSeen() {
        prefs.edit().putLong(LOG_SEEN_AT, System.currentTimeMillis()).apply()
        problemsFlow.value = 0
    }

    private companion object {
        const val LOG_SEEN_AT = "log_seen_at"
    }

    /** Bundle apply and undo, one control at a time through [changes]. */
    val bundles: BundleRunner by lazy { BundleRunner(changes) }

    init {
        shizuku.start()
        // Re-run the audit when Shizuku starts, stops or is allowed, so the tier shown stays true.
        shizuku.state.drop(1).onEach { audit.refresh() }.launchIn(appScope)
        // Screens re-run the audit after every change and on resume, so this is where the log is checked:
        // settings Android or the user changed back since, a failed audit, and the banner count.
        audit.state.onEach { load ->
            withContext(Dispatchers.IO) {
                when (load) {
                    is AuditLoad.Ready -> runCatching { changes.checkDrift() }
                    is AuditLoad.Failed -> report(LogLevel.ERROR, "Couldn't check settings", load.message)
                    AuditLoad.Loading -> Unit
                }
                runCatching { countUnseen() }
            }
        }.launchIn(appScope)
    }

    fun tier(): Tier = tiers.current()

    fun canWriteSettings(): Boolean = tiers.canWriteSettings()

    /** Uses Shizuku to give this app secure settings access, so Setup needs no computer step. */
    fun grantSettingsWithShizuku(): Boolean {
        val argv = ShellAllowlist.argv(
            Mechanism.Shell("pm.grant", listOf(appContext.packageName, "android.permission.WRITE_SECURE_SETTINGS")),
        )
        val out = runCatching { shell.run(argv) }
        val ok = out.getOrNull()?.exitCode == 0 && canWriteSettings()
        if (!ok) {
            val why = out.exceptionOrNull()?.let { it.message ?: it::class.simpleName }
                ?: out.getOrNull()?.let { r ->
                    if (r.exitCode == 0) "The command ran, but Android still reports no access"
                    else r.stderr.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "Exit code ${r.exitCode}"
                }
                ?: "Unknown reason"
            report(LogLevel.ERROR, "Shizuku couldn't grant secure settings access", why)
        }
        return ok
    }
}
