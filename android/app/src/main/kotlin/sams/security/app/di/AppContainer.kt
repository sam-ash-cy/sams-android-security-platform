package sams.security.app.di

import android.content.Context
import android.os.Build
import sams.security.app.BuildConfig
import sams.security.core.Brand
import sams.security.core.Bundle
import sams.security.core.ImportedProfile
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import sams.security.app.SecurityApplication
import sams.security.app.R
import sams.security.app.data.AuditRepository
import sams.security.catalogue.Catalogue
import sams.security.core.Control
import sams.security.executors.AndroidStateSource
import sams.security.executors.SettingsWriter
import sams.security.privilege.ShizukuAccess
import sams.security.privilege.TierDetector
import sams.security.core.Mechanism
import sams.security.core.ShellAllowlist
import sams.security.executors.ShellExecutor
import sams.security.store.ShellChangeManager
import sams.security.core.ShellState
import sams.security.core.AppSettings
import sams.security.app.data.SettingsRepository
import sams.security.app.work.BackgroundCheckWorker
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import sams.security.core.StateSource
import sams.security.privilege.ShizukuState
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import sams.security.store.BundleRunner
import sams.security.store.ChangeManager
import sams.security.store.FileSnapshotStore
import sams.security.store.LogRetention
import sams.security.store.LogLevel
import sams.security.app.data.AuditLoad
import sams.security.app.data.AppLogger
import sams.security.app.data.AppPrefs
import sams.security.app.data.ConfirmationStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext

/** The container, for Route composables. Only Routes and the shared AppScaffold call it; Screens take plain state so previews and tests need no container. */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as SecurityApplication).container

/** Hand-built dependencies, created once in [sams.security.app.SecurityApplication]. No DI framework. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Shizuku status for Setup and the tier header (ADR 0006). */
    val shizuku = ShizukuAccess(appContext)
    private val tiers = TierDetector(appContext, shizuku)
    private val shell = ShellExecutor(shizuku::newProcess)

    /** The app log and the banner count of unseen problems. */
    val log = AppLogger(appContext, appScope)

    /** First-run Setup, the last build seen and what background checks saw. */
    val prefs = AppPrefs(appContext, appScope, log)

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
    val visibleBundles: List<Bundle> by lazy {
        catalogue.bundles.map { b ->
            b.copy(controls = b.controls.filter { id ->
                id !in brand.hiddenControls && catalogue[id]?.category !in brand.hiddenCategories
            })
        }.filter { it.controls.isNotEmpty() }
    }

    /**
     * The last checked import, previewed as a bundle before anything changes (ADR 0010 Update M6). Memory only:
     * an import isn't kept once the app's process ends.
     */
    @Volatile var importedProfile: ImportedProfile? = null

    /**
     * The app's own settings (ADR 0018). A brand `settings` block that breaks the rules (lowers a security
     * default, hides a protected row) is ignored and logged; CI rejects such a brand before release.
     */
    val settings: SettingsRepository by lazy {
        val block = brand.settings
        val problems = block?.let(AppSettings::violations).orEmpty()
        if (problems.isNotEmpty()) log.report(LogLevel.WARNING, "Brand settings ignored", problems.joinToString("; "))
        SettingsRepository(appContext.getSharedPreferences("settings", Context.MODE_PRIVATE), block.takeIf { problems.isEmpty() })
    }

    /** The app lock (ADR 0018). */
    val lock = LockController(appContext) { settings }

    @Volatile private var visibleCache: Pair<Pair<Boolean, Boolean>, List<Control>>? = null

    /**
     * Controls that apply to this device's OS version and maker, minus any the brand hides. Unverified
     * controls show only with "Show experimental controls" on, Caution packages only with "Show advanced controls".
     */
    val visibleControls: List<Control> get() {
        val flags = settings.isOn(AppSettings.SHOW_EXPERIMENTAL) to settings.isOn(AppSettings.SHOW_ADVANCED)
        visibleCache?.let { (cached, list) -> if (cached == flags) return list }
        return catalogue.visible(
            "android", Build.VERSION.SDK_INT, Build.MANUFACTURER, brand = brand,
            showExperimental = flags.first, showAdvanced = flags.second,
        ).also { visibleCache = flags to it }
    }

    /** Shizuku-tier snapshot, write, read back and undo; also answers the audit's read-only shell reads. */
    private val shellChanges: ShellChangeManager by lazy {
        ShellChangeManager(snapshotStore, shell, Build.FINGERPRINT, System::currentTimeMillis)
    }
    private val snapshotStore by lazy { FileSnapshotStore(File(appContext.filesDir, "snapshots.json")) }

    /**
     * Public reads, plus Shizuku reads of packages and kill switches while Shizuku is ready (ADR 0007).
     * When it isn't, those controls show "Not checked" rather than a guess.
     */
    private val stateSource = object : StateSource by AndroidStateSource(appContext) {
        override fun shellState(c: Control): ShellState =
            if (shizuku.state.value == ShizukuState.READY) shellChanges.state(c) else ShellState.NotChecked
    }

    /** Settings-only controls the user said they changed (ADR 0007). A change re-runs the audit. */
    val confirmationStore: ConfirmationStore = ConfirmationStore(appContext) { audit.refresh() }

    val audit: AuditRepository = AuditRepository(
        files = { catalogue.files },
        visibleControls = { visibleControls },
        stateSource = stateSource,
        tier = { tiers.current() },
        scope = appScope,
        dispatcher = Dispatchers.Default,
        confirmations = confirmationStore::confirmations,
        fingerprint = Build.FINGERPRINT,
    )

    /** Snapshot, write, read back, undo (ADR 0007). Snapshots stay in app-internal storage (ADR 0010). */
    val changes: ChangeManager by lazy {
        ChangeManager(
            snapshotStore,
            SettingsWriter(appContext.contentResolver),
            Build.FINGERPRINT,
            shell = shellChanges,
            log = log.events,
            clock = System::currentTimeMillis,
        )
    }

    /** Bundle apply and undo, one control at a time through [changes]. */
    val bundles: BundleRunner by lazy { BundleRunner(changes) }

    init {
        prefs.noteOsUpdate()
        shizuku.start()
        // Keeps the background check scheduled exactly while it is on, at the chosen interval.
        settings.values
            .map { (it[AppSettings.BACKGROUND_CHECK] == "true") to (it[AppSettings.CHECK_EVERY]?.toLongOrNull() ?: 24L) }
            .distinctUntilChanged()
            .onEach { (on, hours) -> BackgroundCheckWorker.sync(appContext, on, hours) }
            .launchIn(appScope)
        // Old log entries go at start and whenever the retention changes; pending changes always stay.
        settings.values.map { it[AppSettings.LOG_RETENTION] }.distinctUntilChanged()
            .onEach { withContext(Dispatchers.IO) { pruneLogs() } }
            .launchIn(appScope)
        // Re-run the audit when Shizuku starts, stops or is allowed, so the tier shown stays true.
        shizuku.state.drop(1).onEach { audit.refresh() }.launchIn(appScope)
        // Screens re-run the audit after every change and on resume, so this is where the log is checked:
        // settings Android or the user changed back since, a failed audit, and the banner count.
        audit.state.onEach { load ->
            withContext(Dispatchers.IO) {
                when (load) {
                    is AuditLoad.Ready -> runCatching { changes.checkDrift() }
                    is AuditLoad.Failed -> log.report(LogLevel.ERROR, "Couldn't check settings", load.message)
                    AuditLoad.Loading -> Unit
                }
                runCatching { log.countUnseen() }
            }
        }.launchIn(appScope)
    }

    fun canWriteSettings(): Boolean = tiers.canWriteSettings()

    /** Applies "Keep logs for" to both logs. Blocking file IO: call off the main thread. */
    fun pruneLogs(now: Long = System.currentTimeMillis()) {
        val maxAge = (settings.get(AppSettings.LOG_RETENTION).toLongOrNull() ?: 90L) * LogRetention.DAY_MS
        runCatching { log.events.prune(now, maxAge) }
        // A failed rewrite leaves the old history file in place, so nothing an undo needs is lost.
        runCatching { snapshotStore.prune(now, maxAge) }.onFailure { log.report(LogLevel.WARNING, "Couldn't trim the audit log", it.message.orEmpty()) }
        log.countUnseen()
    }

    /** Empties the App log. Blocking file IO. */
    fun clearAppLog() {
        log.events.clear()
        log.countUnseen()
    }

    /** Empties the Audit log apart from changes that can still be undone; restore points go. Blocking file IO, may throw. */
    fun clearAuditLog() = snapshotStore.clear()

    /**
     * Uses Shizuku to give this app secure settings access, so Setup needs no computer step.
     * Returns null on success, else the reason, which Setup shows and the app log keeps.
     */
    fun grantSettingsWithShizuku(): String? {
        val argv = ShellAllowlist.argv(
            Mechanism.Shell("pm.grant", listOf(appContext.packageName, "android.permission.WRITE_SECURE_SETTINGS")),
        )
        val out = runCatching { shell.run(argv) }
        if (out.getOrNull()?.exitCode == 0 && canWriteSettings()) return null
        val why = out.exceptionOrNull()?.let { it.message ?: it::class.simpleName }
            ?: out.getOrNull()?.let { r ->
                if (r.exitCode == 0) appContext.getString(R.string.setup_grant_reason_no_access)
                else r.stderr.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: appContext.getString(R.string.setup_grant_reason_exit_code, r.exitCode)
            }
            ?: appContext.getString(R.string.setup_grant_reason_unknown)
        log.report(LogLevel.ERROR, "Shizuku couldn't grant secure settings access", why)
        return why
    }
}
