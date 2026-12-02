package hardening.executors

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.webkit.WebView
import hardening.core.Mechanism
import hardening.core.Namespace
import hardening.core.StateSource
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Tier-none [StateSource]: public settings reads plus a few platform facts. Never writes. */
class AndroidStateSource(private val context: Context) : StateSource {
    private val settings = SettingsReader(context.contentResolver)

    override fun setting(namespace: Namespace, key: String): String? = settings.read(Mechanism.Setting(namespace, key))

    override fun fact(name: String): String? = when (name) {
        "keyguard:secure" -> context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure?.toString()
        "build:security_patch_age_days" -> runCatching {
            ChronoUnit.DAYS.between(LocalDate.parse(Build.VERSION.SECURITY_PATCH), LocalDate.now()).toString()
        }.getOrNull()
        // The WebView in use; the webview_provider key is normally unset, so it can't answer this.
        "webview:package" -> runCatching { WebView.getCurrentWebViewPackage()?.packageName }.getOrNull()
        else -> null
    }

    override fun hasFeature(name: String): Boolean = context.packageManager.hasSystemFeature(name)
}
