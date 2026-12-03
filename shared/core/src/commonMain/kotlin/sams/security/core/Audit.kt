package sams.security.core

/** Outcome of reading one control (M1 is read-only; nothing here writes). */
enum class Status { PASS, FAIL, UNKNOWN, MANUAL, INFO }

data class Finding(val control: Control, val status: Status, val value: String?, val reason: String)

data class Score(val pass: Int, val fail: Int, val unknown: Int, val manual: Int, val info: Int) {
    /** Percentage of scored controls that pass, or null when nothing could be scored. */
    val percent: Int? get() = if (pass + fail == 0) null else pass * 100 / (pass + fail)
}

/**
 * Read-only state the evaluator may query. Platform code implements it; returning null means
 * the value is unset or not readable at the current tier.
 */
interface StateSource {
    fun setting(namespace: Namespace, key: String): String?

    /** Derived facts named by `info.source`, e.g. `keyguard:secure` or `build:security_patch_age_days`. */
    fun fact(name: String): String?

    /** Whether the device has hardware [name] (an Android feature); null when the platform can't tell. */
    fun hasFeature(name: String): Boolean? = null

    /**
     * The current state of a Shizuku-tier control with a fixed target (a package or a kill switch), in
     * [ShellCommands] words. [ShellState.NotChecked] by default: the platform has no shell, or Shizuku isn't running.
     */
    fun shellState(c: Control): ShellState = ShellState.NotChecked
}

/** A read of a Shizuku-tier control (ADR 0007). Reads only; the audit never writes. */
sealed interface ShellState {
    data object NotChecked : ShellState
    data object NotInstalled : ShellState
    data class Unreadable(val reason: String) : ShellState
    data class Current(val state: String) : ShellState
}

object Evaluator {
    private val INFO_SETTING = Regex("^setting:(global|secure|system):([a-z][a-z0-9_.]{0,80})$")

    /** Facts a platform [StateSource] must answer; catalogue validation rejects any other `info.source`. */
    val knownFacts: Set<String> = setOf(
        "keyguard:secure", "build:security_patch_age_days", "webview:package",
        // NfcAdapter.isEnabled and DevicePolicyManager.getActiveAdmins: public reads, no permission.
        "nfc:enabled", "device_admin:packages",
        // AdvancedProtectionManager (Android 16): needs the normal QUERY_ADVANCED_PROTECTION_MODE permission.
        "advanced_protection:enabled",
    )

    fun isKnownInfoSource(source: String): Boolean = INFO_SETTING.matches(source) || source in knownFacts

    fun evaluate(controls: List<Control>, source: StateSource): List<Finding> = controls.map { evaluate(it, source) }

    /** Reason given when the device lacks the hardware a control [Control.requires]. */
    const val NO_HARDWARE = "This phone doesn't have this hardware, so there's nothing to change"

    fun evaluate(c: Control, source: StateSource): Finding =
        if (c.requires != null && source.hasFeature(c.requires) == false) Finding(c, Status.INFO, null, NO_HARDWARE)
        else evaluateMechanism(c, source)

    private fun evaluateMechanism(c: Control, source: StateSource): Finding = when (val m = c.mechanism) {
        is Mechanism.Setting -> read(c) { source.setting(m.namespace, m.key) }
        is Mechanism.Info -> when {
            m.source == null -> Finding(c, Status.MANUAL, null, "Check this yourself")
            else -> {
                val match = INFO_SETTING.matchEntire(m.source)
                if (match != null) {
                    read(c) { source.setting(Namespace.valueOf(match.groupValues[1].uppercase()), match.groupValues[2]) }
                } else {
                    val v = try { source.fact(m.source) } catch (_: SecurityException) { null }
                    if (v == null) Finding(c, Status.UNKNOWN, null, "This device didn't report it") else score(c, v)
                }
            }
        }
        is Mechanism.Intent -> Finding(c, Status.MANUAL, null, "Check and change this in Settings")
        is Mechanism.Package -> shell(c, source)
        is Mechanism.Shell -> if (ShellCommands.handles(c)) shell(c, source) else Finding(c, Status.MANUAL, null, "Turn this on with Shizuku when you need it")
        is Mechanism.DomainList -> Finding(c, Status.MANUAL, null, "Open the list and add it to your DNS or firewall app")
        is Mechanism.AppOp, is Mechanism.Permission, is Mechanism.NetPolicy ->
            if (ShellCommands.needsApp(c)) Finding(c, Status.MANUAL, null, "Set per app: enter an app's package name to change it")
            else shell(c, source)
    }

    /** Reason shown for Shizuku-tier controls when Shizuku isn't running; the score leaves them out. */
    const val SHIZUKU_DOWN = "Not checked: Shizuku not running"

    /**
     * Scores a Shizuku-tier control from [StateSource.shellState]. A package that isn't installed passes.
     * Kill switches are on-demand, so their state is reported, never scored.
     */
    private fun shell(c: Control, source: StateSource): Finding {
        val t = try { ShellCommands.target(c, null) } catch (e: Exception) {
            return Finding(c, Status.UNKNOWN, null, e.message ?: "Can't be checked")
        }
        return when (val r = try { source.shellState(c) } catch (_: Exception) { ShellState.Unreadable("Couldn't read the current state") }) {
            ShellState.NotChecked -> Finding(c, Status.MANUAL, null, SHIZUKU_DOWN)
            is ShellState.Unreadable -> Finding(c, Status.UNKNOWN, null, r.reason)
            ShellState.NotInstalled ->
                if (t.kind == ShellKind.PACKAGE) Finding(c, Status.PASS, null, "Not installed")
                else Finding(c, Status.INFO, null, "The app isn't installed")
            is ShellState.Current -> when {
                t.kind == ShellKind.SENSOR -> Finding(c, Status.INFO, r.state, if (r.state == ShellCommands.BLOCKED) "Blocked now" else "Allowed now")
                r.state == ShellCommands.hardenedState(c, t) -> Finding(c, Status.PASS, r.state, "Matches ${r.state}")
                else -> Finding(c, Status.FAIL, r.state, "Expected ${ShellCommands.hardenedState(c, t)}")
            }
        }
    }

    /**
     * A settings key: null means unset (Android then uses its built-in default), a SecurityException
     * means Android hides it from apps. Unset keys fall back to [Control.default] when the catalogue knows it.
     */
    private inline fun read(c: Control, get: () -> String?): Finding {
        val raw = try { get() } catch (_: SecurityException) {
            return Finding(c, Status.UNKNOWN, null, "Android doesn't let apps read this setting")
        }
        if (raw != null || c.default != null) return score(c, raw ?: c.default!!)
        val want = c.hardened
        return when {
            want == null -> Finding(c, Status.INFO, null, "Not set, so Android uses its built-in default")
            matches(want, "") -> Finding(c, Status.PASS, null, "Not set, which is the hardened state")
            else -> Finding(c, Status.FAIL, null, "Not set, so Android uses its built-in default. Set it to be sure")
        }
    }

    private fun score(c: Control, value: String): Finding {
        val want = c.hardened ?: return Finding(c, Status.INFO, value, "Report only")
        return if (matches(want, value)) Finding(c, Status.PASS, value, "Matches $want")
        else Finding(c, Status.FAIL, value, "Expected $want")
    }

    /** `hardened` grammar: alternatives split by `|`; each is `<=N`, `>=N`, or an exact string (empty allowed). */
    fun matches(want: String, value: String): Boolean = want.split('|').any { alt ->
        when {
            alt.startsWith("<=") -> value.trim().toLongOrNull()?.let { it <= alt.drop(2).toLong() } ?: false
            alt.startsWith(">=") -> value.trim().toLongOrNull()?.let { it >= alt.drop(2).toLong() } ?: false
            else -> value.trim() == alt
        }
    }

    fun score(findings: List<Finding>): Score = Score(
        findings.count { it.status == Status.PASS }, findings.count { it.status == Status.FAIL },
        findings.count { it.status == Status.UNKNOWN }, findings.count { it.status == Status.MANUAL },
        findings.count { it.status == Status.INFO },
    )
}
