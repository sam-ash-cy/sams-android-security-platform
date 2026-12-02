package hardening.executors

import android.content.ContentResolver
import android.net.Uri
import android.provider.Settings
import hardening.core.Mechanism
import hardening.core.Namespace
import hardening.core.SettingCommands
import hardening.core.SettingsAccess

/**
 * Tier `write_secure_settings` executor (ADR 0006). Takes only an argv built by [SettingCommands];
 * [SettingCommands.parse] re-checks it against the allowlist and deny list before anything is written.
 */
class SettingsWriter(private val resolver: ContentResolver) : SettingsAccess {
    /**
     * Reads straight from the provider. `Settings.*.getString` keeps an in-process cache that can
     * return the old value right after a write, so read-back must not use it (ADR 0007).
     */
    override fun read(namespace: Namespace, key: String): String? =
        // The provider's GET call (what `settings get` uses) follows keys moved between tables,
        // which a plain table query does not.
        resolver.call(SETTINGS_URI, "GET_${namespace.name.lowercase()}", key, null)?.getString("value")

    override fun run(argv: List<String>) {
        val p = SettingCommands.parse(argv)
        if (p.delete) {
            // Same provider call `settings delete` uses; needs WRITE_SECURE_SETTINGS.
            resolver.call(SETTINGS_URI, "DELETE_${p.namespace.name.lowercase()}", p.key, null)
            Thread.sleep(SETTLE_MS)
            return
        }
        val ok = when (p.namespace) {
            Namespace.GLOBAL -> Settings.Global.putString(resolver, p.key, p.value)
            Namespace.SECURE -> Settings.Secure.putString(resolver, p.key, p.value)
            Namespace.SYSTEM -> Settings.System.putString(resolver, p.key, p.value)
        }
        check(ok) { "The system refused the write" }
        // Let listeners that reset a key (One UI, carrier config) act before the read-back.
        Thread.sleep(SETTLE_MS)
    }

    private companion object {
        const val SETTLE_MS = 400L
        val SETTINGS_URI: Uri = Uri.parse("content://${Settings.AUTHORITY}")
    }
}
