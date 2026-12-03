package sams.security.core

/**
 * Settings access at tier `write_secure_settings` (ADR 0006). Platform code implements it.
 * [run] only accepts an argv built by [SettingCommands], which goes through [ShellAllowlist.argv].
 */
interface SettingsAccess {
    fun read(namespace: Namespace, key: String): String?

    /** Runs `settings put <ns> <key> <value>` or `settings delete <ns> <key>`; throws on failure. */
    fun run(argv: List<String>)
}

/** Builds validated `settings put|delete` invocations. Every write in the app is built here. */
object SettingCommands {
    fun put(namespace: Namespace, key: String, value: String): List<String> =
        ShellAllowlist.argv(Mechanism.Shell("settings.put", listOf(namespace.wire, key, value)))

    fun delete(namespace: Namespace, key: String): List<String> =
        ShellAllowlist.argv(Mechanism.Shell("settings.delete", listOf(namespace.wire, key)))

    /** Restores [before]: puts it back, or deletes the key when it was unset. */
    fun restore(namespace: Namespace, key: String, before: String?): List<String> =
        if (before == null) delete(namespace, key) else put(namespace, key, before)

    const val REPORT_ONLY = "Report only, nothing to change"
    const val AMBIGUOUS = "Several values are acceptable. Pick one in Settings"

    /**
     * The value to write for [c]: its single exact `hardened` value, else the bound of a range
     * (`<=60000` writes `60000`). Null when the control is audit-only or lists several exact values,
     * because the app can't know which one the user wants (e.g. `off|opportunistic` Private DNS).
     */
    fun hardenedValue(c: Control): String? {
        val alts = c.hardened?.split('|') ?: return null
        val exact = alts.filter { !it.startsWith("<=") && !it.startsWith(">=") }
        if (exact.size > 1) return null
        return exact.singleOrNull() ?: alts.first().drop(2).takeIf { it.toLongOrNull() != null }
    }

    /** Null when [c] can be written by M2's settings executor, otherwise the reason it can't. */
    fun unwritableReason(c: Control): String? {
        if (c.hardened == null) return REPORT_ONLY
        if (c.mechanism !is Mechanism.Setting) return "This isn't a setting the app can write"
        when (c.tier) {
            Tier.WRITE_SECURE_SETTINGS -> Unit
            Tier.SHIZUKU -> return "Changing this needs Shizuku"
            Tier.SETTINGS_UI, Tier.NONE -> return "Android only lets you change this in system Settings"
        }
        DenyList.violation(c)?.let { return it }
        val value = hardenedValue(c) ?: return AMBIGUOUS
        return try { put(c.mechanism.namespace, c.mechanism.key, value); null } catch (e: DeniedException) { e.message }
    }

    /** Parses an argv built above back into its parts; anything else is rejected. */
    fun parse(argv: List<String>): Parsed {
        require(argv.size >= 4 && argv[0] == "settings") { "not a settings command" }
        val ns = Namespace.entries.firstOrNull { it.wire == argv[2] } ?: throw IllegalArgumentException("bad namespace")
        val parsed = when {
            argv[1] == "put" && argv.size == 5 -> Parsed(ns, argv[3], argv[4], delete = false)
            argv[1] == "delete" && argv.size == 4 -> Parsed(ns, argv[3], null, delete = true)
            else -> throw IllegalArgumentException("only settings put|delete are supported")
        }
        // Re-validate, so a hand-built argv can't bypass the allowlist or the deny list.
        val check = if (parsed.delete) delete(ns, parsed.key) else put(ns, parsed.key, parsed.value!!)
        require(check == argv) { "argv does not match its allowlisted form" }
        return parsed
    }

    data class Parsed(val namespace: Namespace, val key: String, val value: String?, val delete: Boolean)
}

val Namespace.wire: String get() = name.lowercase()
