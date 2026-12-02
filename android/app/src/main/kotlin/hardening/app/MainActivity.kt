package hardening.app

import android.content.ActivityNotFoundException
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
import hardening.executors.AndroidStateSource
import hardening.privilege.TierDetector

class MainActivity : ComponentActivity() {
    private val catalogue by lazy { loadCatalogue() }
    private var findings by mutableStateOf<List<Finding>>(emptyList())
    private var tier by mutableStateOf(Tier.NONE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MonoTheme {
                Surface(Modifier.fillMaxSize()) {
                    var category by rememberSaveable { mutableStateOf<String?>(null) }
                    var controlId by rememberSaveable { mutableStateOf<String?>(null) }
                    BackHandler(enabled = category != null || controlId != null) {
                        if (controlId != null) controlId = null else category = null
                    }
                    val detail = controlId?.let { id -> findings.firstOrNull { it.control.id == id } }
                    val file = category?.let { c -> catalogue.files.firstOrNull { it.category == c } }
                    when {
                        detail != null -> DetailScreen(detail, ::openSettings)
                        file != null -> CategoryScreen(file.title, findings.filter { it.control.category == file.category }) { controlId = it }
                        else -> OverviewScreen(tier, catalogue.files, findings) { category = it }
                    }
                }
            }
        }
    }

    /** Re-reads state whenever the user returns, e.g. after changing something in Settings. */
    override fun onResume() {
        super.onResume()
        tier = TierDetector(this).current()
        val visible = catalogue.visible("android", Build.VERSION.SDK_INT, Build.MANUFACTURER)
        findings = Evaluator.evaluate(visible, AndroidStateSource(this))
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
