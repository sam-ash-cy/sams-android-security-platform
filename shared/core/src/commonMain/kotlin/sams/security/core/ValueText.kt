package sams.security.core

/** Turns raw setting values into words people read: catalogue labels first, then On/Off for 0/1 booleans. */
object ValueText {
    private val BOOL = setOf("0", "1")

    /** `appops` modes in words; "ignore" and "deny" both stop the app using it. */
    private val APP_OP_MODES = mapOf(
        "allow" to "Allowed",
        "ignore" to "Denied",
        "deny" to "Denied",
        "default" to "System default",
        "foreground" to "Only while in use",
    )

    fun isBoolean(c: Control): Boolean = c.hardened in BOOL && c.labels.isEmpty()

    fun label(c: Control, value: String): String {
        c.labels[value.trim()]?.let { return it }
        if (isBoolean(c) && value.trim() in BOOL) return if (value.trim() == "1") "On" else "Off"
        if (c.unit == "ms") value.trim().toLongOrNull()?.let { return duration(it) }
        if (c.mechanism is Mechanism.AppOp) APP_OP_MODES[value.trim()]?.let { return it }
        return value.ifEmpty { "(empty)" }
    }

    /** Milliseconds in words: "Immediately", "5 seconds", "1 minute 30 seconds", "7 days"; Int.MAX_VALUE is "Never". */
    fun duration(ms: Long): String {
        if (ms >= Int.MAX_VALUE) return "Never"
        if (ms <= 0) return "Immediately"
        if (ms < 1000) return "$ms milliseconds"
        var s = ms / 1000
        val parts = listOf(86_400L to "day", 3_600L to "hour", 60L to "minute", 1L to "second").mapNotNull { (size, name) ->
            val n = s / size; s %= size
            if (n == 0L) null else "$n $name" + if (n == 1L) "" else "s"
        }
        return parts.take(2).joinToString(" ")
    }

    /** Hardened target in words; `|` alternatives become "A or B", `<=N`/`>=N` become "N or less/more". */
    fun target(c: Control): String? = c.hardened?.split('|')?.joinToString(" or ") { alt ->
        when {
            alt.startsWith("<=") -> "${label(c, alt.drop(2))} or less"
            alt.startsWith(">=") -> "${label(c, alt.drop(2))} or more"
            else -> label(c, alt)
        }
    }

    /** "Should be Off, currently On", or null when there's nothing to compare. */
    fun comparison(c: Control, value: String?): String? {
        val want = target(c) ?: return null
        return if (value == null) "Should be $want" else "Should be $want, currently ${label(c, value)}"
    }
}
