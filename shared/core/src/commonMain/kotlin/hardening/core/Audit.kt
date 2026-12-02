package hardening.core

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
}

object Evaluator {
    private val INFO_SETTING = Regex("^setting:(global|secure|system):([a-z][a-z0-9_.]{0,80})$")

    /** Facts a platform [StateSource] must answer; catalogue validation rejects any other `info.source`. */
    val knownFacts: Set<String> = setOf("keyguard:secure", "build:security_patch_age_days")

    fun isKnownInfoSource(source: String): Boolean = INFO_SETTING.matches(source) || source in knownFacts

    fun evaluate(controls: List<Control>, source: StateSource): List<Finding> = controls.map { evaluate(it, source) }

    fun evaluate(c: Control, source: StateSource): Finding = when (val m = c.mechanism) {
        is Mechanism.Setting -> score(c, safeRead { source.setting(m.namespace, m.key) })
        is Mechanism.Info -> when {
            m.source == null -> Finding(c, Status.MANUAL, null, "Check this yourself")
            else -> {
                val match = INFO_SETTING.matchEntire(m.source)
                val v = safeRead {
                    if (match != null) {
                        source.setting(Namespace.valueOf(match.groupValues[1].uppercase()), match.groupValues[2])
                    } else {
                        source.fact(m.source)
                    }
                }
                score(c, v)
            }
        }
        is Mechanism.Intent -> Finding(c, Status.MANUAL, null, "Check and change this in Settings")
        else -> Finding(c, Status.UNKNOWN, null, "Needs Shizuku to read")
    }

    private inline fun safeRead(read: () -> String?): String? = try { read() } catch (_: SecurityException) { null }

    private fun score(c: Control, raw: String?): Finding {
        val value = raw ?: c.default
            ?: return Finding(c, Status.UNKNOWN, null, "Unset or not readable without more privilege")
        val want = c.hardened ?: return Finding(c, Status.INFO, value, "Audit only")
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
