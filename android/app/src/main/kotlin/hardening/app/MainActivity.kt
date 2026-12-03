package hardening.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import hardening.core.AppSettings
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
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
        // Window protections follow the Settings page (ADR 0018) for as long as the activity lives.
        container.settings.values.onEach(::applyWindowSettings).launchIn(lifecycleScope)
        setContent {
            val theme = container.settings.values.collectAsStateWithLifecycle().value[AppSettings.THEME]
            val dark = when (theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
            // A new link resets the stack; rotation keeps the same key, so the saved stack is restored.
            AppTheme(darkTheme = dark, accent = container.brand.accent) { key(start) { AppNavDisplay(start) } }
        }
    }

    /**
     * Hide in Recents uses setRecentsScreenshotEnabled on Android 13+, else FLAG_SECURE, which also blocks
     * screenshots. Overlay hiding needs Android 12 and the normal HIDE_OVERLAY_WINDOWS permission.
     */
    private fun applyWindowSettings(values: Map<String, String>) {
        val hideRecents = values[AppSettings.HIDE_IN_RECENTS] == "true"
        val noScreenshots = values[AppSettings.BLOCK_SCREENSHOTS] == "true"
        val secure = noScreenshots || (hideRecents && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
        if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!hideRecents)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) window.setHideOverlayWindows(values[AppSettings.BLOCK_OVERLAYS] == "true")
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
     * First launch without write access opens Setup over Overview until the user makes a choice there
     * (Setup marks it). The app needs no runtime permission dialogs: write access comes from adb or
     * Shizuku, which Setup walks through.
     */
    private fun offerSetupOnce() {
        if (start != listOf(Route.Overview) || container.canWriteSettings() || container.setupOffered) return
        start = listOf(Route.Overview, Route.Setup)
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
