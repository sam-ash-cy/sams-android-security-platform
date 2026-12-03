package sams.security.core

/**
 * What the opt-in background check tells the user (ADR 0018). Pure, so the rules are tested off-device.
 * Notification text names controls and counts, never setting values (ADR 0010's rule for logs).
 */
object BackgroundChecks {
    /** A security update older than this is reported, once per patch level. */
    const val OLD_PATCH_DAYS = 90

    enum class Kind { DRIFT, SHIZUKU_STOPPED, OLD_PATCH }

    data class Alert(val kind: Kind, val title: String, val text: String)

    /**
     * What earlier checks saw. [lastDriftAt] is the newest "changed back" log entry already handled;
     * [patchReported] the patch level already reported as old.
     */
    data class Seen(val lastDriftAt: Long = 0L, val shizukuWasReady: Boolean = false, val patchReported: String? = null)

    data class Outcome(val alerts: List<Alert>, val seen: Seen)

    /**
     * [drift] is every "changed back" entry in the log as (time, control title). [Seen] moves on even for
     * a notification that is off, so turning one on later doesn't report an old backlog.
     */
    fun check(
        seen: Seen,
        notify: Set<Kind>,
        drift: List<Pair<Long, String>>,
        shizukuReady: Boolean,
        patch: String?,
        todayEpochDay: Long,
    ): Outcome {
        val alerts = mutableListOf<Alert>()
        val fresh = drift.filter { it.first > seen.lastDriftAt }
        if (Kind.DRIFT in notify && fresh.isNotEmpty()) alerts += driftAlert(fresh.map { it.second }.distinct())
        if (Kind.SHIZUKU_STOPPED in notify && seen.shizukuWasReady && !shizukuReady) {
            alerts += Alert(Kind.SHIZUKU_STOPPED, "Shizuku stopped", "Changes made with Shizuku aren't being checked. Start Shizuku to check them again.")
        }
        val age = patch?.let(::epochDay)?.let { todayEpochDay - it }
        val oldPatch = age != null && age > OLD_PATCH_DAYS && patch != seen.patchReported
        if (Kind.OLD_PATCH in notify && oldPatch) {
            alerts += Alert(Kind.OLD_PATCH, "Security update is $age days old", "Android's security patch is from $patch. Check for a system update.")
        }
        val next = Seen(
            lastDriftAt = maxOf(seen.lastDriftAt, fresh.maxOfOrNull { it.first } ?: 0L),
            shizukuWasReady = shizukuReady,
            patchReported = if (Kind.OLD_PATCH in notify && oldPatch) patch else seen.patchReported,
        )
        return Outcome(alerts, next)
    }

    private fun driftAlert(titles: List<String>): Alert {
        val head = if (titles.size == 1) "1 setting was changed back" else "${titles.size} settings were changed back"
        val names = titles.take(3).joinToString(", ") + if (titles.size > 3) " and ${titles.size - 3} more" else ""
        return Alert(Kind.DRIFT, head, "$names. Open the app to apply them again.")
    }

    /** Days since 1970-01-01 for an ISO `yyyy-MM-dd` date, or null if it isn't one. */
    fun epochDay(iso: String): Long? {
        val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(iso) ?: return null
        val (y0, mo, d) = m.destructured.toList().map { it.toLong() }
        if (mo !in 1..12 || d !in 1..31) return null
        // Days-from-civil (Howard Hinnant): no date library is needed in common code for this one use.
        val y = if (mo <= 2) y0 - 1 else y0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (if (mo > 2) mo - 3 else mo + 9) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }
}
