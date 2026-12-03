package sams.security.executors

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.nfc.NfcAdapter
import android.content.Context
import android.os.Build
import android.security.advancedprotection.AdvancedProtectionManager
import android.webkit.WebView
import sams.security.core.Mechanism
import sams.security.core.Namespace
import sams.security.core.StateSource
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
        "nfc:enabled" -> runCatching { NfcAdapter.getDefaultAdapter(context)?.isEnabled?.toString() }.getOrNull()
        // Package names only, sorted so the value is stable between audits.
        "device_admin:packages" -> runCatching {
            context.getSystemService(DevicePolicyManager::class.java)?.activeAdmins.orEmpty()
                .map { it.packageName }.distinct().sorted().joinToString(", ")
        }.getOrNull()
        "advanced_protection:enabled" -> advancedProtection()
        else -> null
    }

    /** Null before Android 16 or when the OEM build has no such service. */
    private fun advancedProtection(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return null
        return runCatching {
            context.getSystemService(AdvancedProtectionManager::class.java)?.isAdvancedProtectionEnabled?.toString()
        }.getOrNull()
    }

    override fun hasFeature(name: String): Boolean = context.packageManager.hasSystemFeature(name)
}
