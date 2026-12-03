package sams.security.core

/** The user said they changed a Settings-only control themselves, on build [fingerprint] (ADR 0007). */
data class Confirmation(val atEpochMs: Long, val fingerprint: String)

/**
 * Settings-only controls can't be read, so the user confirms them. A confirmation holds until the OS
 * build changes: updates can reset settings, so the control then asks to be confirmed again.
 * Confirmations never change the score; the app only shows what it has read.
 */
object Confirmations {
    const val CONFIRMED = "You confirmed you changed this in Settings"
    const val CONFIRM_AGAIN = "Confirm again: Android was updated since you confirmed this"

    /** True for controls the app can't read and the user changes in Settings. */
    fun confirmable(f: Finding): Boolean = f.status == Status.MANUAL && when (val m = f.control.mechanism) {
        is Mechanism.Intent -> true
        is Mechanism.Info -> m.source == null
        else -> false
    }

    /** True when [c] was confirmed on another build, so it should be confirmed again. */
    fun stale(c: Confirmation, fingerprint: String): Boolean = c.fingerprint != fingerprint

    fun annotate(findings: List<Finding>, confirmed: Map<String, Confirmation>, fingerprint: String): List<Finding> =
        findings.map { f ->
            val c = confirmed[f.control.id]
            if (c == null || !confirmable(f)) f
            else f.copy(reason = if (stale(c, fingerprint)) CONFIRM_AGAIN else CONFIRMED)
        }

    /** Stored form `<epochMs>|<fingerprint>`; null when it can't be parsed. */
    fun decode(raw: String): Confirmation? {
        val at = raw.substringBefore('|', "").toLongOrNull() ?: return null
        return Confirmation(at, raw.substringAfter('|'))
    }

    fun encode(c: Confirmation): String = "${c.atEpochMs}|${c.fingerprint}"
}
