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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BundlesTest {
    private class FakeDevice(val values: MutableMap<String, String>) : SettingsAccess {
        override fun read(namespace: Namespace, key: String) = values["${namespace.wire}:$key"]
        override fun run(argv: List<String>) {
            val p = SettingCommands.parse(argv)
            val k = "${p.namespace.wire}:${p.key}"
            if (p.delete) values.remove(k) else values[k] = p.value!!
        }
    }

    private fun setting(key: String, hardened: String = "0") = Control(
        id = "s.$key", title = "T", summary = "S", category = "x", mechanism = Mechanism.Setting(Namespace.GLOBAL, key),
        hardened = hardened, tier = Tier.WRITE_SECURE_SETTINGS, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    private fun other(id: String, m: Mechanism, tier: Tier) =
        Control(id = id, title = "T", summary = "S", category = "x", mechanism = m, tier = tier, risk = Risk.LOW, confidence = Confidence.VERIFIED)

    private val pkg = other("p.pkg", Mechanism.Package("com.example.telemetry"), Tier.SHIZUKU)
    private val ui = other("u.ui", Mechanism.Intent("android.settings.SETTINGS"), Tier.SETTINGS_UI)
    private val list = other("d.list", Mechanism.DomainList("l"), Tier.NONE)
    private val info = other("i.info", Mechanism.Info(), Tier.NONE)
    private val a = setting("key_a")
    private val b = setting("key_b")
    private val ambiguous = setting("key_c", hardened = "off|opportunistic")
    private val all = listOf(a, b, ambiguous, pkg, ui, list, info)
    private val ids = all.map { it.id }.toSet()

    @Test fun planSkipsWhatCantBeWrittenWithAReason() {
        val plan = BundlePlanner.plan(all, Tier.WRITE_SECURE_SETTINGS, available = ids - b.id, passing = setOf(ui.id))
        val byId = plan.associateBy { it.control.id }
        assertIs<BundleStep.Apply>(byId.getValue(a.id))
        assertEquals(BundlePlanner.NOT_HERE, (byId.getValue(b.id) as BundleStep.Skip).reason)
        assertEquals(SettingCommands.AMBIGUOUS, (byId.getValue(ambiguous.id) as BundleStep.Skip).reason)
        assertEquals(BundlePlanner.NEEDS_SHIZUKU, (byId.getValue(pkg.id) as BundleStep.Skip).reason)
        assertIs<BundleStep.Done>(byId.getValue(ui.id))
        assertEquals(BundlePlanner.EXPORT, (byId.getValue(list.id) as BundleStep.Skip).reason)
        assertEquals(BundlePlanner.AUDIT_ONLY, (byId.getValue(info.id) as BundleStep.Skip).reason)
        assertEquals(all.map { it.id }, plan.map { it.control.id }, "plan keeps bundle order")
    }

    @Test fun shizukuTierAppliesFixedPackagesButNotPerAppControls() {
        val perApp = other("p.perm", Mechanism.Permission("android.permission.CAMERA"), Tier.SHIZUKU)
        val ids = setOf(pkg.id, perApp.id, a.id)
        val plan = BundlePlanner.plan(listOf(pkg, perApp, a), Tier.SHIZUKU, ids, emptySet(), canWriteSettings = false).associateBy { it.control.id }
        assertIs<BundleStep.Apply>(plan.getValue(pkg.id))
        assertEquals(BundlePlanner.PICK_APP, (plan.getValue(perApp.id) as BundleStep.Skip).reason)
        // Shizuku alone doesn't give the settings grant.
        assertEquals(BundlePlanner.NEEDS_ACCESS, (plan.getValue(a.id) as BundleStep.Skip).reason)
    }

    @Test fun nothingIsWrittenWithoutAccess() {
        val plan = BundlePlanner.plan(listOf(a), Tier.NONE, setOf(a.id), emptySet())
        assertEquals(BundlePlanner.NEEDS_ACCESS, (plan.single() as BundleStep.Skip).reason)
    }

    @Test fun unsetSystemKeyWithoutDefaultIsSkippedNotOffered() {
        val sys = other("s.sys", Mechanism.Setting(Namespace.SYSTEM, "bt_disc"), Tier.WRITE_SECURE_SETTINGS).copy(hardened = "0")
        val withDefault = sys.copy(id = "s.sys2", default = "1")
        val ids = setOf(sys.id, withDefault.id, a.id)
        val plan = BundlePlanner.plan(listOf(sys, withDefault, a), Tier.WRITE_SECURE_SETTINGS, ids, emptySet(), unset = ids)
            .associateBy { it.control.id }
        assertEquals(BundlePlanner.NO_UNDO, (plan.getValue(sys.id) as BundleStep.Skip).reason)
        // A known default can be put back, and an unset Global or Secure key is simply deleted again.
        assertIs<BundleStep.Apply>(plan.getValue(withDefault.id))
        assertIs<BundleStep.Apply>(plan.getValue(a.id))
        // The same System key with a value now is offered as usual.
        assertIs<BundleStep.Apply>(BundlePlanner.plan(listOf(sys), Tier.WRITE_SECURE_SETTINGS, ids, emptySet()).single())
    }

    @Test fun applyThenUndoRestoresEveryValue() {
        val dev = FakeDevice(mutableMapOf("global:key_a" to "1", "global:other" to "1"))
        var now = 0L
        val changes = ChangeManager(InMemorySnapshotStore(), dev, "fp", clock = { now++ })
        val runner = BundleRunner(changes)
        val before = dev.values.toMap()
        val plan = BundlePlanner.plan(listOf(a, b, pkg), Tier.WRITE_SECURE_SETTINGS, setOf(a.id, b.id, pkg.id), emptySet())

        val results = runner.apply(plan, bundleId = "bundle")
        assertEquals(listOf(a.id, b.id), results.map { it.first.id })
        assertTrue(results.all { it.second is ChangeResult.Verified })
        assertEquals("0", dev.values["global:key_a"])
        assertEquals("0", dev.values["global:key_b"])
        assertEquals(2, runner.undoable("bundle"))
        assertEquals(0, runner.undoable("another"))

        // A change outside the bundle is left alone by the bundle's undo.
        val outside = setting("other")
        changes.apply(outside)
        val undone = runner.undo("bundle")
        assertEquals(setOf(a.id, b.id), undone.keys)
        assertTrue(undone.values.all { it is ChangeResult.Verified })
        assertEquals(before["global:key_a"], dev.values["global:key_a"])
        assertEquals(null, dev.values["global:key_b"], "an unset key is deleted again")
        assertEquals(setOf(outside.id), changes.pending().keys)
    }

    @Test fun undoLeavesAChangeMadeByHandToTheSameControl() {
        val dev = FakeDevice(mutableMapOf("global:key_a" to "1", "global:key_b" to "1"))
        var now = 0L
        val changes = ChangeManager(InMemorySnapshotStore(), dev, "fp", clock = { now++ })
        val runner = BundleRunner(changes)
        changes.apply(a, null) // by hand, on the control's own page
        val plan = BundlePlanner.plan(listOf(a, b), Tier.WRITE_SECURE_SETTINGS, setOf(a.id, b.id), emptySet())
        runner.apply(plan, bundleId = "bundle")

        assertEquals(1, runner.undoable("bundle"))
        assertEquals(setOf(b.id), runner.undo("bundle").keys)
        assertEquals("0", dev.values["global:key_a"], "the hand change stays")
        assertEquals("1", dev.values["global:key_b"])
        assertEquals(setOf(a.id), changes.pending().keys)
        assertEquals(null, changes.pending().getValue(a.id).bundleId)
    }

    @Test fun bundleIdSurvivesARestartAndOldFilesStillLoad() {
        val f = java.io.File.createTempFile("snaps", ".json")
        f.writeText("""[{"controlId":"old","before":"1","after":"0","atEpochMs":1}]""")
        FileSnapshotStore(f).record(Snapshot("new", "1", "0", 2, bundleId = "bundle"))
        assertEquals(listOf(null, "bundle"), FileSnapshotStore(f).history().map { it.bundleId })
        f.delete()
    }

    /** M6: an imported profile's picked option is what gets written, and a value outside the options never is. */
    @Test fun choicesFromAProfileAreWritten() {
        val timeout = setting("screen_off_timeout", hardened = "<=60000").copy(options = listOf("30000", "60000"))
        val dev = FakeDevice(mutableMapOf("global:screen_off_timeout" to "600000"))
        val runner = BundleRunner(ChangeManager(InMemorySnapshotStore(), dev, "fp", clock = { 0L }))
        val plan = BundlePlanner.plan(listOf(timeout), Tier.WRITE_SECURE_SETTINGS, setOf(timeout.id), emptySet(), choices = mapOf(timeout.id to "30000"))
        assertEquals(BundleStep.Apply(timeout, "30000"), plan.single())
        assertIs<ChangeResult.Verified>(runner.apply(plan).single().second)
        assertEquals("30000", dev.values["global:screen_off_timeout"])

        val bad = BundlePlanner.plan(listOf(timeout), Tier.WRITE_SECURE_SETTINGS, setOf(timeout.id), emptySet(), choices = mapOf(timeout.id to "999999"))
        assertIs<ChangeResult.Failed>(runner.apply(bad).single().second)
    }
}
