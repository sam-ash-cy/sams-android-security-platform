package sams.security.core

/** Output of one allowlisted command. */
data class ShellOutput(val exitCode: Int, val stdout: String, val stderr: String)

/**
 * Runs commands at tier `shizuku` (ADR 0006). Implementations take only an argv built by
 * [ShellAllowlist.argv], re-check it with [ShellAllowlist.parse], and never use a shell string.
 */
fun interface ShellRunner {
    fun run(argv: List<String>): ShellOutput
}

/** What a Shizuku-tier control changes on this device. The wire names are stored in snapshots. */
enum class ShellKind(val wire: String) {
    PACKAGE("package"), APPOP("appop"), PERMISSION("permission"), NETPOLICY("netpolicy"),

    /** A device-wide camera or microphone kill switch; the target's `pkg` is the sensor name. */
    SENSOR("sensor");

    companion object {
        fun fromWire(wire: String?): ShellKind? = entries.firstOrNull { it.wire == wire }
    }
}

/** One package, or one app's app-op, permission or background-data policy. */
data class ShellTarget(val kind: ShellKind, val pkg: String, val name: String? = null) {
    /** Snapshot key: `pkg` or `pkg|NAME`. */
    val key: String get() = if (name == null) pkg else "$pkg|$name"

    companion object {
        fun fromKey(kind: ShellKind, key: String): ShellTarget {
            val parts = key.split('|')
            require(parts.size in 1..2) { "bad snapshot key" }
            return ShellTarget(kind, parts[0], parts.getOrNull(1))
        }
    }
}

/**
 * Builds and parses the allowlisted commands for Shizuku-tier controls. States are plain words so
 * snapshots stay readable: `enabled|disabled`, `granted|revoked`, `restricted|allowed`, or an app-op mode.
 */
object ShellCommands {
    const val ENABLED = "enabled"
    const val DISABLED = "disabled"
    const val GRANTED = "granted"
    const val REVOKED = "revoked"
    const val RESTRICTED = "restricted"
    const val ALLOWED = "allowed"
    const val BLOCKED = "blocked"
    private val SENSORS = mapOf("sensor_privacy.camera" to "camera", "sensor_privacy.microphone" to "microphone")
    /** Sensor ids in `dumpsys sensor_privacy` (SensorPrivacyManager.Sensors). */
    private val SENSOR_IDS = mapOf("microphone" to 1, "camera" to 2)
    private val MODES = setOf("allow", "ignore", "deny", "default", "foreground")
    private val PKG = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    /** True when [c] is a change [target] handles: a package, app-op, permission, network policy or kill switch. */
    fun handles(c: Control): Boolean = when (val m = c.mechanism) {
        is Mechanism.Package, is Mechanism.AppOp, is Mechanism.Permission, is Mechanism.NetPolicy -> true
        is Mechanism.Shell -> m.verb in SENSORS
        else -> false
    }

    /** True when [c] names an app-op, permission or network policy but leaves the app to the user. */
    fun needsApp(c: Control): Boolean = when (val m = c.mechanism) {
        is Mechanism.AppOp -> m.pkg == null
        is Mechanism.Permission -> m.pkg == null
        is Mechanism.NetPolicy -> m.pkg == null
        else -> false
    }

    /** The target for [c], using [app] when the control applies to any app. Throws with a readable reason. */
    fun target(c: Control, app: String?): ShellTarget {
        fun pkg(fixed: String?): String {
            val p = (fixed ?: app?.trim()).orEmpty()
            require(p.isNotEmpty()) { "Choose an app first" }
            require(PKG.matches(p)) { "\"$p\" is not a package name" }
            if (DenyList.isPackageDenied(p)) throw DeniedException("package $p is protected and can't be changed")
            return p
        }
        return when (val m = c.mechanism) {
            is Mechanism.Package -> ShellTarget(ShellKind.PACKAGE, pkg(m.pkg))
            is Mechanism.AppOp -> ShellTarget(ShellKind.APPOP, pkg(m.pkg), m.op)
            is Mechanism.Permission -> ShellTarget(ShellKind.PERMISSION, pkg(m.pkg), m.permission)
            is Mechanism.NetPolicy -> ShellTarget(ShellKind.NETPOLICY, pkg(m.pkg))
            is Mechanism.Shell -> ShellTarget(ShellKind.SENSOR, SENSORS[m.verb] ?: throw IllegalArgumentException("Not a Shizuku change"))
            else -> throw IllegalArgumentException("Not a Shizuku change")
        }
    }

    /** Snapshot id: the control id, plus the app when the control applies to any app. */
    fun snapshotId(c: Control, t: ShellTarget): String = if (needsApp(c)) "${c.id}@${t.pkg}" else c.id

    /**
     * The hardened state for [t]. An app-op control may name its mode in `hardened`, else `ignore`.
     * `allow` must be named explicitly: some ops are protective when allowed, such as
     * AUTO_REVOKE_PERMISSIONS_IF_UNUSED, where `ignore` would switch the protection off.
     */
    fun hardenedState(c: Control, t: ShellTarget): String = when (t.kind) {
        ShellKind.PACKAGE -> DISABLED
        ShellKind.PERMISSION -> REVOKED
        ShellKind.NETPOLICY -> RESTRICTED
        ShellKind.SENSOR -> BLOCKED
        ShellKind.APPOP -> c.hardened?.takeIf { it in MODES } ?: "ignore"
    }

    /** Lists [pkg] with its uid; empty output means it is not installed for user 0. */
    fun installed(pkg: String) = argv("pm.list-packages", pkg)

    /** Parses `package:<pkg> uid:<n>` for exactly [pkg]. */
    fun uid(stdout: String, pkg: String): Int? = stdout.lineSequence().map { it.trim() }
        .mapNotNull { Regex("^package:(\\S+) uid:(\\d+)$").matchEntire(it) }
        .firstOrNull { it.groupValues[1] == pkg }?.groupValues?.get(2)?.toIntOrNull()

    fun readArgv(t: ShellTarget): List<String> = when (t.kind) {
        ShellKind.PACKAGE -> argv("pm.list-disabled", t.pkg)
        ShellKind.APPOP -> argv("appops.get", t.pkg, t.name!!)
        ShellKind.PERMISSION -> argv("package.dump", t.pkg)
        ShellKind.NETPOLICY -> argv("netpolicy.restrict-bg.list")
        ShellKind.SENSOR -> argv("dumpsys", "sensor_privacy")
    }

    /** The current state from [readArgv]'s output, or null when it can't be told. */
    fun parseState(t: ShellTarget, stdout: String, uid: Int?): String? = when (t.kind) {
        ShellKind.PACKAGE -> if (stdout.lineSequence().any { it.trim() == "package:${t.pkg}" }) DISABLED else ENABLED
        ShellKind.APPOP -> {
            // A package-mode line looks like `OP: ignore; time=...`; no line means the op is at its default.
            val line = stdout.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("${t.name}: ") }
            if (line == null) "default" else line.removePrefix("${t.name}: ").takeWhile { it.isLetter() }.takeIf { it in MODES }
        }
        ShellKind.PERMISSION -> Regex("(?m)^\\s*${Regex.escape(t.name!!)}: granted=(true|false)")
            .find(stdout)?.groupValues?.get(1)?.let { if (it == "true") GRANTED else REVOKED }
        ShellKind.NETPOLICY -> uid?.let { u ->
            val ids = stdout.substringAfter(':', "").split(' ', '\n', '\r', '\t').filter { it.isNotBlank() }
            if (u.toString() in ids) RESTRICTED else ALLOWED
        }
        ShellKind.SENSOR -> sensorState(stdout, t.pkg)
    }

    /** The command that puts [t] into [state]. Throws [DeniedException] for anything off the allowlist. */
    fun writeArgv(t: ShellTarget, state: String, uid: Int?): List<String> = when (t.kind) {
        ShellKind.PACKAGE -> when (state) {
            DISABLED -> argv("pm.disable-user", t.pkg)
            ENABLED -> argv("pm.enable", t.pkg)
            else -> throw DeniedException("unknown package state $state")
        }
        ShellKind.APPOP -> argv("appops.set", t.pkg, t.name!!, state)
        ShellKind.PERMISSION -> when (state) {
            REVOKED -> argv("pm.revoke", t.pkg, t.name!!)
            GRANTED -> argv("pm.grant", t.pkg, t.name!!)
            else -> throw DeniedException("unknown permission state $state")
        }
        ShellKind.NETPOLICY -> {
            val u = uid ?: throw DeniedException("app uid unknown")
            when (state) {
                RESTRICTED -> argv("netpolicy.restrict-bg.add", u.toString())
                ALLOWED -> argv("netpolicy.restrict-bg.remove", u.toString())
                else -> throw DeniedException("unknown network state $state")
            }
        }
        ShellKind.SENSOR -> when (state) {
            BLOCKED -> argv("sensor_privacy.${t.pkg}")
            ALLOWED -> argv("sensor_privacy.${t.pkg}.disable")
            else -> throw DeniedException("unknown sensor state $state")
        }
    }

    /**
     * Reads the software toggle for [sensor] for user 0 from `dumpsys sensor_privacy`:
     * `sensor=<id> toggles={ toggle_type=1 state_type=<1 on|2 off> }`. No entry means it was never turned on.
     * Null when the dump isn't the expected format, so nothing is written blind.
     */
    fun sensorState(stdout: String, sensor: String): String? {
        val id = SENSOR_IDS[sensor] ?: return null
        if (!stdout.contains("SENSOR PRIVACY MANAGER STATE")) return null
        val user0 = Regex("user_id=0\\b").find(stdout) ?: return ALLOWED
        val rest = stdout.substring(user0.range.last + 1)
        val section = rest.substring(0, Regex("user_id=\\d+").find(rest)?.range?.first ?: rest.length)
        val block = Regex("sensor=$id\\b(.*?)(?=sensor=\\d|$)", RegexOption.DOT_MATCHES_ALL).find(section)?.groupValues?.get(1)
            ?: return ALLOWED
        val software = Regex("toggle_type=1\\s+state_type=(\\d)").find(block)?.groupValues?.get(1) ?: return ALLOWED
        return when (software) { "1" -> BLOCKED; "2" -> ALLOWED; else -> null }
    }

    private fun argv(verb: String, vararg args: String) = ShellAllowlist.argv(Mechanism.Shell(verb, args.toList()))
}
