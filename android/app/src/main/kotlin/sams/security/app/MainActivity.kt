package sams.security.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import sams.security.core.AppSettings
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import sams.security.app.security.Biometrics
import sams.security.app.ui.resolve
import sams.security.app.ui.screens.lock.LockScreen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import sams.security.app.ui.navigation.AppNavDisplay
import sams.security.app.ui.navigation.DeepLinks
import sams.security.app.ui.navigation.Route
import sams.security.app.ui.theme.AppTheme

/** A FragmentActivity because BiometricPrompt needs one for the app lock (ADR 0018). */
class MainActivity : FragmentActivity() {
    private val container get() = (application as SecurityApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Before any prompt, and on every recreation, so a prompt left open by a rotation still reports back.
        container.lock.attach(this)
        start = initialStack()
        if (savedInstanceState == null) offerSetupOnce()
        // Window protections follow the Settings page (ADR 0018) for as long as the activity lives.
        container.settings.values.onEach(::applyWindowSettings).launchIn(lifecycleScope)
        container.lock.refreshLock()
        setContent {
            val theme = container.settings.values.collectAsStateWithLifecycle().value[AppSettings.THEME]
            val dark = when (theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
            // Not lifecycle-aware: onStop may lock, and the first frame back must already be the lock screen.
            val locked = container.lock.locked.collectAsState().value
            // Keeps the back stack's saved state while the app is locked and its screens aren't composed.
            val saved = rememberSaveableStateHolder()
            AppTheme(darkTheme = dark, accent = container.brand.accent) {
                if (locked) {
                    val message = container.lock.unlockError.collectAsState().value
                    val method = remember { Biometrics.method(this).resolve(this) }
                    val promptTitle = stringResource(R.string.lock_prompt_title, container.brand.appName)
                    LockScreen(container.brand.appName, method, message) {
                        container.lock.unlock(this, promptTitle)
                    }
                } else {
                    // A new link resets the stack; rotation keeps the same key, so the saved stack is restored.
                    saved.SaveableStateProvider("app") { key(start) { AppNavDisplay(start) } }
                }
            }
        }
    }

    override fun onDestroy() {
        container.lock.detach()
        super.onDestroy()
    }

    /** The lock times from when the app leaves the screen (ADR 0018). */
    override fun onStart() {
        super.onStart()
        container.lock.onAppShown()
    }

    override fun onStop() {
        super.onStop()
        // A rotation stops and starts the activity; it isn't leaving the app.
        if (!isChangingConfigurations) container.lock.onAppHidden()
    }

    /**
     * Hide in Recents uses setRecentsScreenshotEnabled on Android 13+, else FLAG_SECURE, which also blocks
     * screenshots. Overlay hiding needs Android 12 and the normal HIDE_OVERLAY_WINDOWS permission.
     */
    private fun applyWindowSettings(values: Map<String, String>) {
        // With the lock on, Recents never shows a screen the lock is there to hide.
        val hideRecents = values[AppSettings.HIDE_IN_RECENTS] == "true" || values[AppSettings.LOCK_APP] == "true"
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
     * First launch without write access opens the Setup wizard's welcome over Overview until the user makes a
     * choice there (the wizard marks it). The app needs no runtime permission dialogs: write access comes
     * from Shizuku or a computer, which the wizard walks through.
     */
    private fun offerSetupOnce() {
        if (start != listOf(Route.Overview) || container.canWriteSettings() || container.prefs.setupOffered) return
        start = listOf(Route.Overview, Route.SetupWizard(welcome = true))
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
