package hardening.store

import kotlinx.serialization.Serializable

/** One recorded write: the value before and after, so it can be reverted (ADR 0007). */
@Serializable
data class Snapshot(val controlId: String, val before: String?, val after: String?, val atEpochMs: Long)

/** Storage for snapshots. Platform implementations keep it in app-internal storage only. */
interface SnapshotStore {
    fun record(snapshot: Snapshot)
    fun history(): List<Snapshot>
    /** Earliest snapshot per control: the value to restore for "Undo all". */
    fun originals(): Map<String, Snapshot> = history().groupBy { it.controlId }.mapValues { it.value.first() }
}

class InMemorySnapshotStore : SnapshotStore {
    private val items = mutableListOf<Snapshot>()
    override fun record(snapshot: Snapshot) { items += snapshot }
    override fun history(): List<Snapshot> = items.toList()
}
