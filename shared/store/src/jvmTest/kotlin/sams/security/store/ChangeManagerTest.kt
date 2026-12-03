package sams.security.store

import sams.security.core.Confidence
import sams.security.core.Control
import sams.security.core.Mechanism
import sams.security.core.Namespace
import sams.security.core.Risk
import sams.security.core.SettingCommands
import sams.security.core.SettingsAccess
import sams.security.core.Tier
import sams.security.core.wire
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChangeManagerTest {
    /** Fake device: a settings map, plus keys the "system" silently refuses to change. */
    private class FakeDevice(val values: MutableMap<String, String> = mutableMapOf(), val sticky: Set<String> = emptySet()) : SettingsAccess {
        val runs = mutableListOf<List<String>>()
        override fun read(namespace: Namespace, key: String) = values["${namespace.wire}:$key"]
        override fun run(argv: List<String>) {
            runs += argv
            val p = SettingCommands.parse(argv)
            val k = "${p.namespace.wire}:${p.key}"
            if (k in sticky) return
            if (p.delete) values.remove(k) else values[k] = p.value!!
        }
    }

    private fun control(key: String, hardened: String = "0", tier: Tier = Tier.WRITE_SECURE_SETTINGS, id: String = "t.$key") = Control(
        id = id, title = "T", summary = "S", category = "x", mechanism = Mechanism.Setting(Namespace.GLOBAL, key),
        hardened = hardened, tier = tier, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    private var now = 1_000L
    private fun manager(device: FakeDevice, store: SnapshotStore = InMemorySnapshotStore()) =
        ChangeManager(store, device, "fp", clock = { now++ })

    @Test fun applyVerifiesAndRevertRestores() {
        val dev = FakeDevice(mutableMapOf("global:adb_wifi_enabled" to "1"))
        val m = manager(dev)
        assertEquals(ChangeResult.Verified("0"), m.apply(control("adb_wifi_enabled")))
        assertEquals("0", dev.values["global:adb_wifi_enabled"])
        assertEquals("1", m.pending().getValue("t.adb_wifi_enabled").before)
        assertIs<ChangeResult.Verified>(m.revert("t.adb_wifi_enabled"))
        assertEquals("1", dev.values["global:adb_wifi_enabled"])
        assertTrue(m.pending().isEmpty())
    }

    @Test fun snapshotIsRecordedBeforeTheWrite() {
        val store = InMemorySnapshotStore()
        val dev = object : SettingsAccess {
            override fun read(namespace: Namespace, key: String) = "1"
            override fun run(argv: List<String>) {
                assertEquals(SnapshotKind.APPLY, store.history().single().kind)
                throw IllegalStateException("boom")
            }
        }
        val r = ChangeManager(store, dev, "fp") { 1L }.apply(control("adb_wifi_enabled"))
        assertIs<ChangeResult.Failed>(r)
        assertEquals(listOf(SnapshotKind.APPLY, SnapshotKind.REJECTED), store.history().map { it.kind })
        assertTrue(store.pending().isEmpty())
    }

    @Test fun unsetKeyIsDeletedOnRevert() {
        val dev = FakeDevice()
        val m = manager(dev)
        assertIs<ChangeResult.Verified>(m.apply(control("adb_wifi_enabled")))
        assertIs<ChangeResult.Verified>(m.revert("t.adb_wifi_enabled"))
        assertNull(dev.values["global:adb_wifi_enabled"])
        assertEquals(listOf("settings", "delete", "global", "adb_wifi_enabled"), dev.runs.last())
    }

    @Test fun rejectedBySystemIsReportedAndNotPending() {
        val dev = FakeDevice(mutableMapOf("global:k" to "1"), sticky = setOf("global:k"))
        val m = manager(dev)
        assertEquals(ChangeResult.Rejected("1"), m.apply(control("k")))
        assertTrue(m.pending().isEmpty())
    }

    @Test fun failedRestoreAfterRejectionStaysUndoable() {
        var v: String? = "1"
        var calls = 0
        val dev = object : SettingsAccess {
            override fun read(namespace: Namespace, key: String) = v
            override fun run(argv: List<String>) { if (++calls == 1) v = "9" else error("restore failed") }
        }
        val m = ChangeManager(InMemorySnapshotStore(), dev, "fp") { now++ }
        assertIs<ChangeResult.Failed>(m.apply(control("k")))
        assertEquals("1", m.pending().getValue("t.k").before)
    }

    @Test fun unsetSystemKeyRestoresDefault() {
        val dev = FakeDevice()
        val c = Control(
            id = "t.sys", title = "T", summary = "S", category = "x", mechanism = Mechanism.Setting(Namespace.SYSTEM, "show_password"),
            hardened = "0", default = "1", tier = Tier.WRITE_SECURE_SETTINGS, risk = Risk.LOW, confidence = Confidence.VERIFIED,
        )
        val m = manager(dev)
        assertIs<ChangeResult.Verified>(m.apply(c))
        assertIs<ChangeResult.Verified>(m.revert("t.sys"))
        assertEquals("1", dev.values["system:show_password"])
        assertIs<ChangeResult.Failed>(manager(FakeDevice()).apply(c.copy(default = null)))
    }

    @Test fun unreadableKeyIsNeverWritten() {
        var runs = 0
        val dev = object : SettingsAccess {
            override fun read(namespace: Namespace, key: String): String? = throw SecurityException("not readable")
            override fun run(argv: List<String>) { runs++ }
        }
        assertIs<ChangeResult.Failed>(ChangeManager(InMemorySnapshotStore(), dev, "fp") { 1L }.apply(control("data_roaming")))
        assertEquals(0, runs)
    }

    @Test fun alreadyHardenedWritesNothing() {
        val dev = FakeDevice(mutableMapOf("global:k" to "0"))
        val m = manager(dev)
        assertIs<ChangeResult.Verified>(m.apply(control("k")))
        assertTrue(dev.runs.isEmpty())
        assertTrue(m.history().isEmpty())
    }

    @Test fun deniedKeyIsNeverWritten() {
        val dev = FakeDevice(mutableMapOf("global:adb_enabled" to "1"))
        assertIs<ChangeResult.Failed>(manager(dev).apply(control("adb_enabled")))
        assertTrue(dev.runs.isEmpty())
    }

    @Test fun wrongTierOrRangeOnlyIsNotWritten() {
        val dev = FakeDevice()
        assertIs<ChangeResult.Failed>(manager(dev).apply(control("k", tier = Tier.SHIZUKU)))
        assertTrue(dev.runs.isEmpty())
    }

    @Test fun rangeOnlyWritesTheBound() {
        val dev = FakeDevice(mutableMapOf("global:k" to "600000"))
        assertEquals(ChangeResult.Verified("30"), manager(dev).apply(control("k", hardened = "<=30")))
    }

    @Test fun unrestorableCurrentValueBlocksTheWrite() {
        val dev = FakeDevice(mutableMapOf("global:k" to "has space; rm -rf /"))
        assertIs<ChangeResult.Failed>(manager(dev).apply(control("k")))
        assertTrue(dev.runs.isEmpty())
    }

    @Test fun undoAllRestoresOriginalsNewestFirst() {
        val dev = FakeDevice(mutableMapOf("global:a" to "1", "global:b" to "2"))
        val m = manager(dev)
        m.apply(control("a")); m.apply(control("b"))
        dev.values["global:a"] = "5" // drifted; re-apply keeps the first original
        m.apply(control("a"))
        val results = m.revertAll()
        assertEquals(listOf("t.b", "t.a"), results.keys.toList()) // ordered by each control's first pending apply
        assertEquals("1", dev.values["global:a"])
        assertEquals("2", dev.values["global:b"])
        assertTrue(m.pending().isEmpty())
    }

    @Test fun parseRejectsHandBuiltCommands() {
        assertFailsWith<SecurityException> { SettingCommands.parse(listOf("settings", "put", "global", "adb_enabled", "1")) }
        assertFailsWith<IllegalArgumentException> { SettingCommands.parse(listOf("pm", "disable-user", "--user", "0", "x.y")) }
        assertFailsWith<SecurityException> { SettingCommands.parse(listOf("settings", "put", "global", "k", "a b")) }
    }

    @Test fun fileStorePersistsAcrossInstances() {
        val dir = Files.createTempDirectory("snapshots").toFile()
        val f = File(dir, "snapshots.json")
        val dev = FakeDevice(mutableMapOf("global:k" to "1"))
        manager(dev, FileSnapshotStore(f)).apply(control("k"))
        val reopened = manager(dev, FileSnapshotStore(f))
        assertEquals("1", reopened.pending().getValue("t.k").before)
        assertIs<ChangeResult.Verified>(reopened.revert("t.k"))
        assertTrue(FileSnapshotStore(f).pending().isEmpty())
    }

    @Test fun unreadableFileIsKeptAside() {
        val dir = Files.createTempDirectory("snapshots").toFile()
        val f = File(dir, "snapshots.json").apply { writeText("not json") }
        assertTrue(FileSnapshotStore(f).history().isEmpty())
        assertTrue(dir.listFiles().orEmpty().any { it.name.startsWith("snapshots.json.unreadable-") })
    }

    @Test fun restorePointPutsBackOnlyLaterChanges() {
        val dev = FakeDevice(mutableMapOf("global:a" to "1", "global:b" to "1", "global:c" to "1"))
        val log = InMemoryEventLog()
        val m = ChangeManager(InMemorySnapshotStore(), dev, "fp", clock = { now++ }, log = log)
        m.apply(control("a"))
        val point = m.createRestorePoint("Before bundle")
        m.apply(control("b"))
        m.revert("t.a") // a goes back to 1 after the point, so restoring sets it to 0 again
        val results = m.restoreTo(point!!)
        assertEquals(setOf("t.b", "t.a"), results.keys)
        assertTrue(results.values.all { it is ChangeResult.Verified })
        assertEquals("0", dev.values["global:a"])
        assertEquals("1", dev.values["global:b"])
        assertEquals("1", dev.values["global:c"])
        // The restore is undoable: undo all brings the original values back.
        m.revertAll()
        assertEquals("1", dev.values["global:a"])
        assertTrue(log.entries().isEmpty()) // nothing went wrong, so nothing is logged
        assertEquals(listOf(point), m.restorePoints())
    }

    @Test fun onlyProblemsAreLogged() {
        val dev = FakeDevice(mutableMapOf("global:k" to "1", "global:s" to "1"), sticky = setOf("global:s"))
        val log = InMemoryEventLog()
        val m = ChangeManager(InMemorySnapshotStore(), dev, "fp", clock = { now++ }, log = log)
        m.apply(control("k"))
        m.apply(control("s"))
        m.revert("t.none")
        assertEquals(listOf(LogLevel.WARNING, LogLevel.ERROR), log.entries().map { it.level })
        assertEquals("t.s", log.entries()[0].controlId)
    }

    @Test fun driftIsLoggedOnce() {
        val dev = FakeDevice(mutableMapOf("global:k" to "1"))
        val log = InMemoryEventLog()
        val m = ChangeManager(InMemorySnapshotStore(), dev, "fp", clock = { now++ }, log = log)
        m.apply(control("k"))
        assertEquals(0, m.checkDrift())
        dev.values["global:k"] = "1" // reset outside the app
        assertEquals(1, m.checkDrift())
        assertEquals(1, m.checkDrift())
        assertEquals(1, log.entries().count { it.title == ChangeManager.DRIFT_TITLE })
    }

    @Test fun eventLogKeepsNewestUpToCap() {
        val f = File(Files.createTempDirectory("log").toFile(), "log.json")
        val log = FileEventLog(f, cap = 3)
        repeat(5) { log.add(LogEntry(it.toLong(), LogLevel.INFO, "e$it")) }
        assertEquals(listOf("e2", "e3", "e4"), FileEventLog(f, cap = 3).entries().map { it.title })
    }

    /** A store that accepts [okWrites] records, then fails like a full disk. */
    private class FailingStore(private var okWrites: Int) : SnapshotStore {
        private val inner = InMemorySnapshotStore()
        override fun record(snapshot: Snapshot) {
            if (okWrites-- <= 0) throw java.io.IOException("disk full")
            inner.record(snapshot)
        }
        override fun history() = inner.history()
    }

    @Test fun restorePointThatCantBeSavedIsLoggedNotThrown() {
        val log = InMemoryEventLog()
        val m = ChangeManager(FailingStore(0), FakeDevice(), "fp", log = log, clock = { now++ })
        assertNull(m.createRestorePoint("Before x"))
        assertEquals(LogLevel.ERROR, log.entries().single().level)
    }

    @Test fun undoThatCantBeRecordedIsAFailureInTheAppLog() {
        val dev = FakeDevice(mutableMapOf("global:adb_wifi_enabled" to "1"))
        val log = InMemoryEventLog()
        val m = ChangeManager(FailingStore(1), dev, "fp", log = log, clock = { now++ })
        assertIs<ChangeResult.Verified>(m.apply(control("adb_wifi_enabled"), null))
        val r = m.revert("t.adb_wifi_enabled")
        assertEquals(ChangeResult.Failed(ChangeManager.NOT_RECORDED), r)
        assertEquals("Undo failed", log.entries().single().title)
    }

    @Test fun bundleStillRunsWhenItsRestorePointCantBeSaved() {
        val dev = FakeDevice(mutableMapOf("global:adb_wifi_enabled" to "1"))
        val log = InMemoryEventLog()
        // Restore point fails (first record), the APPLY snapshot then succeeds.
        val store = object : SnapshotStore {
            val inner = InMemorySnapshotStore()
            override fun record(snapshot: Snapshot) {
                if (snapshot.kind == SnapshotKind.CHECKPOINT) throw java.io.IOException("disk full")
                inner.record(snapshot)
            }
            override fun history() = inner.history()
        }
        val m = ChangeManager(store, dev, "fp", log = log, clock = { now++ })
        val results = BundleRunner(m).apply(listOf(BundleStep.Apply(control("adb_wifi_enabled"))), "Recommended")
        assertIs<ChangeResult.Verified>(results.single().second)
        assertEquals("Couldn't save the restore point", log.entries().single().title)
    }
}
