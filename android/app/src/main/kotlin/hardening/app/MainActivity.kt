package hardening.app

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import hardening.app.ui.navigation.AppNavDisplay
import hardening.app.ui.navigation.DeepLinks
import hardening.app.ui.navigation.Route
import hardening.app.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as HardeningApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        start = initialStack()
        if (savedInstanceState == null) offerSetupOnce()
        setContent {
            // A new link resets the stack; rotation keeps the same key, so the saved stack is restored.
            AppTheme(accent = container.brand.accent) { key(start) { AppNavDisplay(start) } }
        }
    }

    /** singleTop: a link while the app is open replaces the stack instead of opening a second copy. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        start = initialStack()
    }

    private var start: List<Route> by mutableStateOf(listOf(Route.Overview))

    /** Re-reads state whenever the user returns, e.g. after changing something in Settings. */
    override fun onResume() {
        super.onResume()
        container.audit.refresh()
    }

    /**
     * First launch without write access opens Setup over Overview, once. The app needs no runtime
     * permission dialogs: write access comes from adb or Shizuku, which Setup walks through.
     */
    private fun offerSetupOnce() {
        if (start != listOf(Route.Overview) || container.canWriteSettings()) return
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        if (prefs.getBoolean(SETUP_OFFERED, false)) return
        prefs.edit().putBoolean(SETUP_OFFERED, true).apply()
        start = listOf(Route.Overview, Route.Setup)
    }

    private companion object {
        const val SETUP_OFFERED = "setup_offered"
    }

    /** A validated deep link becomes the starting stack; anything else starts at Overview. */
    private fun initialStack(): List<Route> {
        val uri = intent?.data ?: return listOf(Route.Overview)
        return try {
            DeepLinks.resolve(
                scheme = uri.scheme,
                host = uri.host,
                segments = uri.pathSegments.orEmpty(),
                categoryOfControl = { id -> container.visibleControls.firstOrNull { it.id == id }?.category },
                hasCategory = { id -> container.visibleControls.any { it.category == id } },
            )
        } catch (_: IllegalArgumentException) {
            listOf(Route.Overview)
        }
    }
}
