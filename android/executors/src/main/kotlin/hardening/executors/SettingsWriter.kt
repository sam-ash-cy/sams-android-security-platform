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
    private val reader = SettingsReader(resolver)

    override fun read(namespace: Namespace, key: String): String? = reader.read(Mechanism.Setting(namespace, key))

    override fun run(argv: List<String>) {
        val p = SettingCommands.parse(argv)
        if (p.delete) {
            // Same provider call `settings delete` uses; needs WRITE_SECURE_SETTINGS.
            resolver.call(SETTINGS_URI, "DELETE_${p.namespace.name.lowercase()}", p.key, null)
            return
        }
        val ok = when (p.namespace) {
            Namespace.GLOBAL -> Settings.Global.putString(resolver, p.key, p.value)
            Namespace.SECURE -> Settings.Secure.putString(resolver, p.key, p.value)
            Namespace.SYSTEM -> Settings.System.putString(resolver, p.key, p.value)
        }
        check(ok) { "The system refused the write" }
    }

    private companion object {
        val SETTINGS_URI: Uri = Uri.parse("content://${Settings.AUTHORITY}")
    }
}
