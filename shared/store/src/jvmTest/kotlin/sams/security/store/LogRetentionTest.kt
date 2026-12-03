package sams.security.store

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LogRetentionTest {
    private val day = LogRetention.DAY_MS
    private val now = 100 * day

    private fun snap(id: String, kind: SnapshotKind, daysAgo: Int, before: String? = "1") =
        Snapshot(id, before, "0", now - daysAgo * day, kind = kind, label = if (kind == SnapshotKind.CHECKPOINT) "p" else null)

    @Test fun appLogDropsOldEntriesThenKeepsTheNewestUpToTheCap() {
        val entries = (0 until 10).map { LogEntry(now - (9 - it) * day, LogLevel.INFO, "e$it") }
        assertEquals(listOf("e7", "e8", "e9"), LogRetention.events(entries, now, maxAgeMs = 5 * day, cap = 3).map { it.title })
        assertEquals(6, LogRetention.events(entries, now, maxAgeMs = 5 * day).size)
    }

    @Test fun oldPendingChangesSurvivePruningSoUndoStillWorks() {
        val store = InMemorySnapshotStore()
        listOf(
            snap("a", SnapshotKind.APPLY, 200), // pending forever: never undone
            snap("b", SnapshotKind.APPLY, 150), snap("b", SnapshotKind.REVERT, 140), // closed and old
            snap("c", SnapshotKind.APPLY, 120), snap("c", SnapshotKind.REVERT, 110), snap("c", SnapshotKind.APPLY, 100), // re-applied, pending
            snap("p", SnapshotKind.CHECKPOINT, 95),
            snap("d", SnapshotKind.APPLY, 2), snap("d", SnapshotKind.REVERT, 1),
        ).forEach(store::record)
        val before = store.pending()

        store.prune(now, maxAgeMs = 30 * day)

        assertEquals(before, store.pending())
        assertEquals(listOf("a", "c", "d", "d"), store.history().map { it.controlId })
    }

    @Test fun countCapKeepsTheNewestPlusPending() {
        val store = InMemorySnapshotStore()
        store.record(snap("old", SnapshotKind.APPLY, 50))
        (1..5).forEach { store.record(snap("x$it", SnapshotKind.REVERT, 10 - it)) }
        store.prune(now, maxAgeMs = 365 * day, cap = 2)
        assertEquals(listOf("old", "x4", "x5"), store.history().map { it.controlId })
    }

    @Test fun clearKeepsOnlyWhatCanStillBeUndone() {
        val store = InMemorySnapshotStore()
        listOf(snap("a", SnapshotKind.APPLY, 3), snap("p", SnapshotKind.CHECKPOINT, 2), snap("b", SnapshotKind.APPLY, 1), snap("b", SnapshotKind.REVERT, 0))
            .forEach(store::record)
        val pending = store.pending()
        store.clear()
        assertEquals(listOf("a"), store.history().map { it.controlId })
        assertEquals(pending, store.pending())
    }

    @Test fun fileStoresKeepPrunedAndClearedStateAcrossRestarts() {
        val dir = Files.createTempDirectory("retention").toFile()
        val snaps = File(dir, "snapshots.json")
        FileSnapshotStore(snaps).apply {
            record(snap("a", SnapshotKind.APPLY, 200))
            record(snap("b", SnapshotKind.APPLY, 100)); record(snap("b", SnapshotKind.REVERT, 99))
            prune(now, maxAgeMs = 30 * day)
        }
        assertEquals(listOf("a"), FileSnapshotStore(snaps).history().map { it.controlId })

        val events = File(dir, "events.json")
        FileEventLog(events).apply {
            add(LogEntry(now - 60 * day, LogLevel.INFO, "old")); add(LogEntry(now, LogLevel.ERROR, "new"))
            prune(now, maxAgeMs = 30 * day)
        }
        assertEquals(listOf("new"), FileEventLog(events).entries().map { it.title })
        FileEventLog(events).clear()
        assertTrue(FileEventLog(events).entries().isEmpty())
        dir.deleteRecursively()
    }
}
