package sams.security.core

/**
 * Compiled-in shell verb templates (ADR 0010). Catalogue data names a verb; it can never supply a command.
 * Each argument is matched against the regex at the same position.
 */
object ShellAllowlist {
    private val PKG = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    private val KEY = Regex("^[a-z][a-z0-9_.]{0,80}$")
    private val VALUE = Regex("^[A-Za-z0-9_.:,-]{0,64}$")
    private val NS = Regex("^(global|secure|system)$")
    private val OP = Regex("^[A-Z_]{2,48}$")
    private val MODE = Regex("^(allow|ignore|deny|default|foreground)$")
    private val PERM = Regex("^android\\.permission\\.[A-Z_]{2,64}$")
    private val ONOFF = Regex("^(enabled|disabled|enable|disable|on|off)$")
    // Only services the app parses. A free-form name would let it read e.g. `dumpsys account` (ADR 0010).
    private val DUMP = Regex("^(sensor_privacy)$")

    data class Verb(val template: List<String>, val args: List<Regex>, val write: Boolean)

    val verbs: Map<String, Verb> = mapOf(
        "settings.get" to Verb(listOf("settings", "get"), listOf(NS, KEY), write = false),
        "settings.put" to Verb(listOf("settings", "put"), listOf(NS, KEY, VALUE), write = true),
        "settings.delete" to Verb(listOf("settings", "delete"), listOf(NS, KEY), write = true),
        "pm.disable-user" to Verb(listOf("pm", "disable-user", "--user", "0"), listOf(PKG), write = true),
        "pm.enable" to Verb(listOf("pm", "enable", "--user", "0"), listOf(PKG), write = true),
        "pm.revoke" to Verb(listOf("pm", "revoke"), listOf(PKG, PERM), write = true),
        "pm.grant" to Verb(listOf("pm", "grant"), listOf(PKG, PERM), write = true),
        "appops.get" to Verb(listOf("cmd", "appops", "get"), listOf(PKG, OP), write = false),
        "appops.set" to Verb(listOf("cmd", "appops", "set"), listOf(PKG, OP, MODE), write = true),
        "netpolicy.restrict-bg.add" to Verb(listOf("cmd", "netpolicy", "add", "restrict-background-blacklist"), listOf(Regex("^[0-9]{1,7}$")), write = true),
        "netpolicy.restrict-bg.remove" to Verb(listOf("cmd", "netpolicy", "remove", "restrict-background-blacklist"), listOf(Regex("^[0-9]{1,7}$")), write = true),
        "wifi.status" to Verb(listOf("cmd", "wifi", "status"), emptyList(), write = false),
        "wifi.scan-always" to Verb(listOf("cmd", "wifi", "set-scan-always-available"), listOf(ONOFF), write = true),
        "nfc.state" to Verb(listOf("cmd", "nfc"), listOf(ONOFF), write = true),
        "bluetooth.state" to Verb(listOf("cmd", "bluetooth_manager"), listOf(Regex("^(enable|disable)$")), write = true),
        "location.set" to Verb(listOf("cmd", "location", "set-location-enabled"), listOf(Regex("^(true|false)$")), write = true),
        "sensor_privacy.camera" to Verb(listOf("cmd", "sensor_privacy", "enable", "0", "camera"), emptyList(), write = true),
        "sensor_privacy.microphone" to Verb(listOf("cmd", "sensor_privacy", "enable", "0", "microphone"), emptyList(), write = true),
        // Undo for the kill switches (M3); read back with `dumpsys sensor_privacy`.
        "sensor_privacy.camera.disable" to Verb(listOf("cmd", "sensor_privacy", "disable", "0", "camera"), emptyList(), write = true),
        "sensor_privacy.microphone.disable" to Verb(listOf("cmd", "sensor_privacy", "disable", "0", "microphone"), emptyList(), write = true),
        "dumpsys" to Verb(listOf("dumpsys"), listOf(DUMP), write = false),
        // Reads used to snapshot and verify Shizuku-tier changes (M3).
        "pm.list-packages" to Verb(listOf("pm", "list", "packages", "-U", "--user", "0"), listOf(PKG), write = false),
        "pm.list-disabled" to Verb(listOf("pm", "list", "packages", "-d", "--user", "0"), listOf(PKG), write = false),
        "package.dump" to Verb(listOf("dumpsys", "package"), listOf(PKG), write = false),
        "netpolicy.restrict-bg.list" to Verb(listOf("cmd", "netpolicy", "list", "restrict-background-blacklist"), emptyList(), write = false),
    )

    fun violation(m: Mechanism.Shell): String? {
        val verb = verbs[m.verb] ?: return "shell verb ${m.verb} is not allowlisted"
        m.readVerb?.let { if (it !in verbs || verbs.getValue(it).write) return "read verb $it is not an allowlisted read" }
        if (m.args.size != verb.args.size) return "verb ${m.verb} takes ${verb.args.size} args"
        m.args.zip(verb.args).forEach { (a, re) -> if (!re.matches(a)) return "argument '$a' rejected for ${m.verb}" }
        // Any write whose first argument is a package (pm, appops) is refused for denied packages.
        if (verb.write && verb.args.firstOrNull() === PKG && DenyList.isPackageDenied(m.args.first())) return "package ${m.args.first()} is denied"
        if (m.verb == "pm.grant" && m.args.getOrNull(1) in DenyList.forbiddenGrants) return "grant is denied"
        if (m.verb.startsWith("settings.") && m.verb != "settings.get" && DenyList.isKeyDenied(m.args[1])) return "setting key ${m.args[1]} is denied"
        return null
    }

    /** Builds the argv for an allowlisted, validated invocation. Never concatenates into a shell string. */
    fun argv(m: Mechanism.Shell): List<String> {
        violation(m)?.let { throw DeniedException(it) }
        return verbs.getValue(m.verb).template + m.args
    }

    /**
     * Maps an argv back to the allowlisted invocation it came from, re-running every check.
     * Executors call this before running anything, so a hand-built argv can't bypass the allowlist.
     */
    fun parse(argv: List<String>): Mechanism.Shell {
        val match = verbs.entries
            .filter { (_, v) -> argv.size == v.template.size + v.args.size && argv.take(v.template.size) == v.template }
            .map { (name, v) -> Mechanism.Shell(name, argv.drop(v.template.size)) }
            .firstOrNull { violation(it) == null }
            ?: throw DeniedException("command is not an allowlisted invocation")
        return match
    }

    fun isWrite(m: Mechanism.Shell): Boolean = verbs[m.verb]?.write ?: true
}
