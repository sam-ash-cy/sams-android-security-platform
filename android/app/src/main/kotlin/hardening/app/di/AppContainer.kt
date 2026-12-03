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
import hardening.executors.SettingsWriter
import hardening.privilege.ShizukuAccess
import hardening.privilege.TierDetector
import hardening.core.Mechanism
import hardening.core.ShellAllowlist
import hardening.executors.ShellExecutor
import hardening.store.ShellChangeManager
import hardening.core.ShellState
import hardening.core.Confirmation
import hardening.core.Confirmations
import hardening.core.AppSettings
import hardening.app.data.SettingsRepository
import hardening.app.security.Biometrics
import hardening.core.AppLock
import hardening.core.BackgroundChecks
import androidx.core.content.edit
import hardening.app.work.BackgroundCheckWorker
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.fragment.app.FragmentActivity
import hardening.core.StateSource
import hardening.privilege.ShizukuState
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

/** The container, for Route composables. Only Routes and the shared AppScaffold call it; Screens take plain state so previews and tests need no container. */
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

    /**
     * The app's own settings (ADR 0018). A brand `settings` block that breaks the rules (lowers a security
     * default, hides a protected row) is ignored and logged; CI rejects such a brand before release.
     */
    val settings: SettingsRepository by lazy {
        val block = brand.settings
        val problems = block?.let(AppSettings::violations).orEmpty()
        if (problems.isNotEmpty()) report(LogLevel.WARNING, "Brand settings ignored", problems.joinToString("; "))
        SettingsRepository(appContext.getSharedPreferences("settings", Context.MODE_PRIVATE), block.takeIf { problems.isEmpty() })
    }

    /** App lock state (ADR 0018). In memory only, so a new process starts locked. */
    val lock = AppLock(System::currentTimeMillis)

    /**
     * The lock is on and the phone has a screen lock to check against. Without one the lock stays off, so a
     * brand that forces it on can't lock the user out of the app.
     */
    fun lockActive(): Boolean =
        settings.isOn(AppSettings.LOCK_APP) && Biometrics.availability(appContext) == Biometrics.Availability.READY

    fun lockAfterMinutes(): Int = settings.get(AppSettings.LOCK_AFTER).toIntOrNull() ?: 0

    private val lockedFlow = MutableStateFlow(true)

    /** Whether the lock screen shows instead of the app. Starts true; [onAppShown] settles it before the first frame. */
    val locked: StateFlow<Boolean> = lockedFlow.asStateFlow()

    /** Re-reads [locked] after the lock settings change. */
    fun refreshLock() {
        lockedFlow.value = lock.mustUnlock(lockActive())
    }

    fun onAppHidden() {
        lock.hidden(lockAfterMinutes())
        refreshLock()
    }

    /** Call just before sending the user to another app's screen, so the return doesn't ask to unlock at once. */
    fun startTrip() = lock.tripStarted()

    fun onAppShown() {
        lock.shown(lockAfterMinutes())
        refreshLock()
    }

    /** Every lock prompt goes through here, so the lock state and [locked] stay in step with it. */
    fun authenticate(activity: FragmentActivity, title: String, subtitle: String?, onResult: (Biometrics.Result) -> Unit) {
        lock.promptStarted()
        Biometrics.prompt(activity, title, subtitle) { result ->
            lock.promptEnded(result == Biometrics.Result.Success, lockAfterMinutes())
            refreshLock()
            onResult(result)
        }
    }

    @Volatile private var visibleCache: Pair<Boolean, List<Control>>? = null

    /**
     * Controls that apply to this device's OS version and maker, minus any the brand hides. Unverified
     * controls show only with "Show experimental controls" on.
     */
    val visibleControls: List<Control> get() {
        val experimental = settings.isOn(AppSettings.SHOW_EXPERIMENTAL)
        visibleCache?.let { (exp, list) -> if (exp == experimental) return list }
        return catalogue.visible("android", Build.VERSION.SDK_INT, Build.MANUFACTURER, brand = brand, showExperimental = experimental)
            .also { visibleCache = experimental to it }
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

    val audit = AuditRepository(
        files = { catalogue.files },
        visibleControls = { visibleControls },
        stateSource = stateSource,
        tier = { tiers.current() },
        scope = appScope,
        dispatcher = Dispatchers.Default,
        confirmations = ::confirmations,
        fingerprint = Build.FINGERPRINT,
    )

    private val confirmPrefs by lazy { appContext.getSharedPreferences("confirmations", Context.MODE_PRIVATE) }

    /** Settings-only controls the user said they changed, by control id (ADR 0007). */
    fun confirmations(): Map<String, Confirmation> =
        confirmPrefs.all.mapNotNull { (id, v) -> (v as? String)?.let(Confirmations::decode)?.let { id to it } }.toMap()

    /** Records that the user changed [controlId] in Settings on this build, or clears it. Re-runs the audit. */
    fun setConfirmed(controlId: String, confirmed: Boolean) {
        confirmPrefs.edit().apply {
            if (confirmed) putString(controlId, Confirmations.encode(Confirmation(System.currentTimeMillis(), Build.FINGERPRINT)))
            else remove(controlId)
        }.apply()
        audit.refresh()
    }

    /**
     * Stores this build's fingerprint and logs the first start after an OS update. The audit runs on every
     * start anyway; the log entry gives a reset setting context. Confirmations compare fingerprints themselves.
     */
    private fun noteOsUpdate() {
        val last = prefs.getString(BUILD_FINGERPRINT, null)
        if (last == Build.FINGERPRINT) return
        prefs.edit().putString(BUILD_FINGERPRINT, Build.FINGERPRINT).apply()
        if (last != null) {
            appScope.launch(Dispatchers.IO) {
                runCatching { events.add(LogEntry(System.currentTimeMillis(), LogLevel.INFO, OS_UPDATED, "Settings were checked again. Confirm Settings-only items again.")) }
            }
        }
    }

    /** Snapshot, write, read back, undo (ADR 0007). Snapshots stay in app-internal storage (ADR 0010). */
    val changes: ChangeManager by lazy {
        ChangeManager(
            snapshotStore,
            SettingsWriter(appContext.contentResolver),
            Build.FINGERPRINT,
            shell = shellChanges,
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

    /** What earlier background checks saw (ADR 0018); app-internal prefs, like the rest of [prefs]. */
    fun backgroundSeen(): BackgroundChecks.Seen = BackgroundChecks.Seen(
        lastDriftAt = prefs.getLong(BG_LAST_DRIFT_AT, 0L),
        shizukuWasReady = prefs.getBoolean(BG_SHIZUKU_WAS_READY, false),
        patchReported = prefs.getString(BG_PATCH_REPORTED, null),
    )

    fun saveBackgroundSeen(seen: BackgroundChecks.Seen) {
        prefs.edit {
            putLong(BG_LAST_DRIFT_AT, seen.lastDriftAt)
            putBoolean(BG_SHIZUKU_WAS_READY, seen.shizukuWasReady)
            putString(BG_PATCH_REPORTED, seen.patchReported)
        }
    }

    fun markLogSeen() {
        prefs.edit().putLong(LOG_SEEN_AT, System.currentTimeMillis()).apply()
        problemsFlow.value = 0
    }

    /**
     * True once the user has made a choice on the first-run Setup page. Set on a choice, never when the
     * page opens, so backing out by accident offers Setup again on the next launch.
     */
    val setupOffered: Boolean get() = prefs.getBoolean(SETUP_OFFERED, false)

    fun markSetupOffered() {
        prefs.edit().putBoolean(SETUP_OFFERED, true).apply()
    }

    private companion object {
        const val LOG_SEEN_AT = "log_seen_at"
        // Key name is stable: it predates this class and existing installs already hold it.
        const val SETUP_OFFERED = "setup_offered"
        const val BUILD_FINGERPRINT = "build_fingerprint"
        const val OS_UPDATED = "Android was updated"
        const val BG_LAST_DRIFT_AT = "bg_last_drift_at"
        const val BG_SHIZUKU_WAS_READY = "bg_shizuku_was_ready"
        const val BG_PATCH_REPORTED = "bg_patch_reported"
    }

    /** Bundle apply and undo, one control at a time through [changes]. */
    val bundles: BundleRunner by lazy { BundleRunner(changes) }

    init {
        noteOsUpdate()
        shizuku.start()
        // Keeps the background check scheduled exactly while it is on, at the chosen interval.
        settings.values
            .map { (it[AppSettings.BACKGROUND_CHECK] == "true") to (it[AppSettings.CHECK_EVERY]?.toLongOrNull() ?: 24L) }
            .distinctUntilChanged()
            .onEach { (on, hours) -> BackgroundCheckWorker.sync(appContext, on, hours) }
            .launchIn(appScope)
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

    fun canWriteSettings(): Boolean = tiers.canWriteSettings()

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
                if (r.exitCode == 0) "The command ran, but Android still reports no access"
                else r.stderr.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "Exit code ${r.exitCode}"
            }
            ?: "Unknown reason"
        report(LogLevel.ERROR, "Shizuku couldn't grant secure settings access", why)
        return why
    }
}
