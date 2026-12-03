package sams.security.store

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class SnapshotKind {
    /** Recorded before a write; [Snapshot.before] is the value to restore. */
    @SerialName("apply") APPLY,
    /** The control was restored to [Snapshot.after]. */
    @SerialName("revert") REVERT,
    /** The write failed or was rejected by the system and the old value was put back. */
    @SerialName("rejected") REJECTED,
    /** A restore point: a marker in the history, not a change. [Snapshot.label] names it. */
    @SerialName("checkpoint") CHECKPOINT,
    /** Put back to a restore point. Undoable like an APPLY; [Snapshot.before] is the value it replaced. */
    @SerialName("restore") RESTORE,
}

/** One recorded event for a control, with the values before and after (ADR 0007). */
@Serializable
data class Snapshot(
    val controlId: String,
    val before: String?,
    val after: String?,
    val atEpochMs: Long,
    val namespace: String? = null,
    val key: String? = null,
    val buildFingerprint: String = "",
    val kind: SnapshotKind = SnapshotKind.APPLY,
    /** Name of a restore point; null for every other kind. */
    val label: String? = null,
    /**
     * The bundle that made this APPLY, so the bundle's Undo leaves changes made on a control's own page alone
     * (ADR 0007 Update). Null for a change made by hand, for every other kind, and in files written before it.
     */
    val bundleId: String? = null,
)

/** Storage for snapshots. Platform implementations keep it in app-internal storage only. */
interface SnapshotStore {
    fun record(snapshot: Snapshot)
    fun history(): List<Snapshot>

    /** Replaces the whole history with [items], an ordered subset of it. Only retention and clearing call this. */
    fun rewrite(items: List<Snapshot>): Unit = throw UnsupportedOperationException("This store can't be pruned")

    /** Drops entries past the retention window or count; pending changes always stay ([LogRetention.snapshots]). */
    fun prune(now: Long, maxAgeMs: Long, cap: Int = LogRetention.HISTORY_CAP) {
        val h = history()
        val kept = LogRetention.snapshots(h, pending().values, now, maxAgeMs, cap)
        if (kept.size != h.size) rewrite(kept)
    }

    /** Clears the audit history apart from the changes that can still be undone. */
    fun clear() = rewrite(LogRetention.cleared(history(), pending().values))

    /**
     * Changes that can still be undone: per control, the first APPLY since its last REVERT or REJECTED.
     * Its `before` is the original value, even if the control was applied again later.
     */
    fun pending(): Map<String, Snapshot> {
        val open = linkedMapOf<String, Snapshot>()
        history().forEach { s ->
            when (s.kind) {
                SnapshotKind.APPLY, SnapshotKind.RESTORE -> open.putIfAbsent(s.controlId, s)
                SnapshotKind.REVERT, SnapshotKind.REJECTED -> open.remove(s.controlId)
                SnapshotKind.CHECKPOINT -> Unit
            }
        }
        return open
    }
}

class InMemorySnapshotStore : SnapshotStore {
    private val items = mutableListOf<Snapshot>()
    override fun record(snapshot: Snapshot) { items += snapshot }
    override fun history(): List<Snapshot> = items.toList()
    override fun rewrite(items: List<Snapshot>) { this.items.clear(); this.items += items }
}
