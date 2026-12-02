package hardening.app.di

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import hardening.app.HardeningApplication
import hardening.app.data.AuditRepository
import hardening.catalogue.Catalogue
import hardening.core.Control
import hardening.executors.AndroidStateSource
import hardening.privilege.TierDetector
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

    /** Read from the APK's assets only (ADR 0010). Parsing validates it and the deny list. */
    val catalogue: Catalogue by lazy {
        val assets = appContext.assets
        fun read(dir: String) = assets.list(dir).orEmpty().filter { it.endsWith(".json") }.sorted()
            .map { name -> assets.open("$dir/$name").bufferedReader().use { it.readText() } }
        Catalogue.parse(read("controls"), read("bundles"))
    }

    /** Controls that apply to this device's OS version and maker. */
    val visibleControls: List<Control> by lazy {
        catalogue.visible("android", Build.VERSION.SDK_INT, Build.MANUFACTURER)
    }

    val audit = AuditRepository(
        files = { catalogue.files },
        visibleControls = { visibleControls },
        stateSource = AndroidStateSource(appContext),
        tier = { TierDetector(appContext).current() },
        scope = appScope,
        dispatcher = Dispatchers.Default,
    )
}
