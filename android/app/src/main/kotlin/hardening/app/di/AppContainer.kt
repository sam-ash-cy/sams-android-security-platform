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
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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
            ShellChangeManager(store, shell, Build.FINGERPRINT, System::currentTimeMillis),
            System::currentTimeMillis,
        )
    }

    /** Bundle apply and undo, one control at a time through [changes]. */
    val bundles: BundleRunner by lazy { BundleRunner(changes) }

    init {
        shizuku.start()
        // Re-run the audit when Shizuku starts, stops or is allowed, so the tier shown stays true.
        shizuku.state.drop(1).onEach { audit.refresh() }.launchIn(appScope)
    }

    fun tier(): Tier = tiers.current()

    fun canWriteSettings(): Boolean = tiers.canWriteSettings()

    /** Uses Shizuku to give this app secure settings access, so Setup needs no computer step. */
    fun grantSettingsWithShizuku(): Boolean {
        val argv = ShellAllowlist.argv(
            Mechanism.Shell("pm.grant", listOf(appContext.packageName, "android.permission.WRITE_SECURE_SETTINGS")),
        )
        return runCatching { shell.run(argv).exitCode == 0 }.getOrDefault(false) && canWriteSettings()
    }
}
