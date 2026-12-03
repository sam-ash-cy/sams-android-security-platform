package sams.security.store

/**
 * How long the app log and the audit history are kept, and how big they may grow. Both are pruned oldest first,
 * by age and then by count. The audit history never loses a change that Undo or drift checks still need.
 */
object LogRetention {
    const val DAY_MS = 24L * 60 * 60 * 1000

    /** Audit history entries kept at most, besides the pinned ones; one entry is a few hundred bytes. */
    const val HISTORY_CAP = 2000

    fun events(entries: List<LogEntry>, now: Long, maxAgeMs: Long, cap: Int = EVENT_LOG_CAP): List<LogEntry> =
        entries.filter { it.atEpochMs >= now - maxAgeMs }.takeLast(cap)

    /**
     * Keeps snapshots newer than [maxAgeMs], at most [cap] of them, plus every snapshot [SnapshotStore.pending]
     * returns. Pruning drops a prefix in time order apart from those, so each control's pending change is still
     * the first open APPLY or RESTORE afterwards and [SnapshotStore.pending] gives the same answer.
     */
    fun snapshots(history: List<Snapshot>, pending: Collection<Snapshot>, now: Long, maxAgeMs: Long, cap: Int = HISTORY_CAP): List<Snapshot> {
        val pinned = pending.toSet()
        val recent = history.filter { it.atEpochMs >= now - maxAgeMs }.takeLast(cap).toSet()
        return history.filter { it in pinned || it in recent }
    }

    /** "Clear audit log": only the changes that can still be undone stay. Restore points go. */
    fun cleared(history: List<Snapshot>, pending: Collection<Snapshot>): List<Snapshot> {
        val pinned = pending.toSet()
        return history.filter { it in pinned }
    }
}
