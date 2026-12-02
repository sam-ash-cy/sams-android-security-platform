package hardening.core

/** Turns raw setting values into words people read: catalogue labels first, then On/Off for 0/1 booleans. */
object ValueText {
    private val BOOL = setOf("0", "1")

    fun isBoolean(c: Control): Boolean = c.hardened in BOOL && c.labels.isEmpty()

    fun label(c: Control, value: String): String {
        c.labels[value.trim()]?.let { return it }
        if (isBoolean(c) && value.trim() in BOOL) return if (value.trim() == "1") "On" else "Off"
        return value.ifEmpty { "(empty)" }
    }

    /** Hardened target in words; `|` alternatives become "A or B", `<=N`/`>=N` become "N or less/more". */
    fun target(c: Control): String? = c.hardened?.split('|')?.joinToString(" or ") { alt ->
        when {
            alt.startsWith("<=") -> "${alt.drop(2)} or less"
            alt.startsWith(">=") -> "${alt.drop(2)} or more"
            else -> label(c, alt)
        }
    }

    /** "Should be Off · Currently On", or null when there's nothing to compare. */
    fun comparison(c: Control, value: String?): String? {
        val want = target(c) ?: return null
        return if (value == null) "Should be $want" else "Should be $want · Currently ${label(c, value)}"
    }
}
