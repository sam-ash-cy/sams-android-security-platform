package sams.security.executors

import android.content.ContentResolver
import android.provider.Settings
import sams.security.core.Mechanism
import sams.security.core.Namespace

/** Reads a `setting` mechanism at tier none (ADR 0005). Writes go through SettingsWriter. */
class SettingsReader(private val resolver: ContentResolver) {
    fun read(m: Mechanism.Setting): String? = when (m.namespace) {
        Namespace.GLOBAL -> Settings.Global.getString(resolver, m.key)
        Namespace.SECURE -> Settings.Secure.getString(resolver, m.key)
        Namespace.SYSTEM -> Settings.System.getString(resolver, m.key)
    }
}
